import { spawn, spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmdirSync, unlinkSync, writeFileSync } from 'node:fs';
import { connect } from 'node:net';
import { delimiter, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { setTimeout as delay } from 'node:timers/promises';

const root = fileURLToPath(new URL('..', import.meta.url));
const runtime = join(root, '.goodtime');
const windows = process.platform === 'win32';
const suffix = windows ? '.exe' : '';
const args = process.argv.slice(2);
const portIndex = args.lastIndexOf('--port');
const webPort = args.findLast(arg => arg.startsWith('--port='))?.slice(7)
  || (portIndex >= 0 ? args[portIndex + 1] : '5173');
const dbPort = process.env.GOODTIME_POSTGRES_PORT || '55433';
const apiPort = '8080';
const frontend = `http://127.0.0.1:${webPort}`;
const backend = `http://127.0.0.1:${apiPort}`;
const children = new Set();

function command(file, args, options = {}) {
  return spawnSync(file, args, {
    cwd: root, encoding: 'utf8', windowsHide: true, timeout: 30_000, ...options,
  });
}

function required(file, args, options) {
  const result = command(file, args, options);
  if (result.status !== 0) {
    throw new Error(result.error?.message || result.stderr?.trim() || result.stdout?.trim() || `${file} failed.`);
  }
  return result.stdout?.trim();
}

function service(label, file, args, env) {
  const child = spawn(file, args, { cwd: root, env, stdio: ['ignore', 'inherit', 'inherit'], windowsHide: true });
  children.add(child);
  const handle = { stopped: false };
  child.once('error', error => { handle.error = error; });
  child.once('exit', code => { handle.stopped = true; handle.code = code; children.delete(child); });
  handle.check = () => {
    if (handle.error || handle.stopped) throw new Error(`${label} stopped: ${handle.error?.message || `exit code ${handle.code}`}`);
  };
  return handle;
}

async function ready(base) {
  try {
    const response = await fetch(base + '/api/ready', { signal: AbortSignal.timeout(1500) });
    if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) return false;
    const data = await response.json();
    return data.service === 'goodtime' && data.status === 'UP';
  } catch {
    return false;
  }
}

function portOpen(port) {
  return new Promise(resolve => {
    const socket = connect({ host: '127.0.0.1', port: Number(port) });
    const finish = result => { socket.destroy(); resolve(result); };
    socket.setTimeout(1000);
    socket.once('connect', () => finish(true));
    socket.once('error', () => finish(false));
    socket.once('timeout', () => finish(false));
  });
}

async function waitReady(url, child) {
  const deadline = Date.now() + 120_000;
  while (Date.now() < deadline) {
    child.check();
    if (await ready(url)) return;
    await delay(400);
  }
  throw new Error(`Timed out waiting for ${url}/api/ready.`);
}

function postgresBin() {
  const found = [process.env.GOODTIME_POSTGRES_BIN, ...(process.env.PATH || '').split(delimiter)];
  const installs = windows ? join(process.env.ProgramFiles || 'C:/Program Files', 'PostgreSQL') : '/usr/lib/postgresql';
  if (existsSync(installs)) {
    found.push(...readdirSync(installs).sort((a, b) => b.localeCompare(a, undefined, { numeric: true }))
      .map(version => join(installs, version, 'bin')));
  }
  return found.find(dir => dir && ['initdb', 'pg_ctl', 'psql', 'createdb']
    .every(tool => existsSync(join(dir, tool + suffix))));
}

function startNativePostgres(bin, env) {
  const data = join(runtime, 'postgres');
  const run = (tool, args, options) => required(join(bin, tool + suffix), args, options);
  const user = env.DB_USER;
  if (!existsSync(join(data, 'PG_VERSION'))) {
    console.log('Initializing the Astralis development database.');
    const temporary = mkdtempSync(join(runtime, 'init-'));
    const passwordFile = join(temporary, 'password');
    try {
      writeFileSync(passwordFile, env.DB_PASSWORD + '\n', { mode: 0o600 });
      run('initdb', ['-D', data, '-U', user, '-A', 'scram-sha-256', '--pwfile=' + passwordFile, '--locale=C', '--encoding=UTF8']);
    } finally {
      if (existsSync(passwordFile)) unlinkSync(passwordFile);
      rmdirSync(temporary);
    }
  }
  const status = command(join(bin, 'pg_ctl' + suffix), ['-D', data, 'status']);
  if (status.status !== 0) {
    run('pg_ctl', ['-D', data, '-l', join(runtime, 'postgres.log'), '-o', `-h 127.0.0.1 -p ${dbPort}`, '-w', 'start']);
  }
  const connection = ['-h', '127.0.0.1', '-p', dbPort, '-U', user];
  const pgEnv = { ...env, PGPASSWORD: env.DB_PASSWORD };
  const hasDatabase = run('psql', [...connection, '-d', 'postgres', '-Atqc',
    "SELECT 1 FROM pg_database WHERE datname = 'goodtime_db'"], { env: pgEnv });
  if (!hasDatabase) run('createdb', [...connection, 'goodtime_db'], { env: pgEnv });
}

function startDatabase(env) {
  if (env.DB_URL) return;
  env.DB_USER ||= 'goodtime';
  env.DB_PASSWORD ||= 'goodtime_pass';
  const bin = postgresBin();
  if (bin) {
    startNativePostgres(bin, env);
  } else if (command('docker', ['info', '--format', '{{.ServerVersion}}'], { timeout: 8_000 }).status === 0) {
    required('docker', ['compose', 'up', '-d', '--wait', 'postgres'],
      { env: { ...env, GOODTIME_POSTGRES_PORT: dbPort }, timeout: 180_000 });
  } else {
    throw new Error('Install PostgreSQL command-line tools or start Docker Desktop. An existing database can be selected with DB_URL.');
  }
  env.DB_URL = `jdbc:postgresql://127.0.0.1:${dbPort}/goodtime_db`;
}

function java21Home() {
  const candidates = [process.env.GOODTIME_JAVA_HOME, join(runtime, 'java'), process.env.JAVA_HOME];
  for (const directory of candidates) {
    if (directory && existsSync(join(directory, 'release')) && /^JAVA_VERSION="21(?:[."])/m.test(readFileSync(join(directory, 'release'), 'utf8'))) {
      return directory;
    }
  }
  const result = command('java', ['-version']);
  if (/version "21(?:[."])/.test(result.stderr ?? '')) return undefined;
  throw new Error('Java 21 is required. Set JAVA_HOME or GOODTIME_JAVA_HOME to its installation directory.');
}

async function start() {
  if (![webPort, dbPort].every(port => /^\d{1,5}$/.test(port) && Number(port) > 0 && Number(port) <= 65535)) {
    throw new Error('Use valid frontend and database port numbers.');
  }
  mkdirSync(runtime, { recursive: true });
  if (!(await ready(backend))) {
    console.log('Starting Astralis API and checking PostgreSQL.');
    const env = { ...process.env, SERVER_ADDRESS: '127.0.0.1', SERVER_PORT: apiPort };
    const home = java21Home();
    if (home) env.JAVA_HOME = home;
    else delete env.JAVA_HOME;
    startDatabase(env);
    if (!(await ready(backend))) {
      if (await portOpen(apiPort)) throw new Error(`Port ${apiPort} is occupied by a service that is not ready. Stop that process and try again.`);
      const maven = ['-B', 'spring-boot:run'];
      const api = windows
        ? service('Spring Boot', process.env.ComSpec || 'cmd.exe', ['/d', '/c', 'mvn.cmd', ...maven], env)
        : service('Spring Boot', 'mvn', maven, env);
      await waitReady(backend, api);
    }
  }

  if (!(await ready(frontend))) {
    if (await portOpen(webPort)) {
      throw new Error(`Port ${webPort} has a frontend without a working Astralis proxy. Close that process and rerun npm run dev.`);
    }
    const vite = service('Vite', process.execPath,
      [join(root, 'node_modules', 'vite', 'bin', 'vite.js'), '--host', '127.0.0.1', '--port', webPort, '--strictPort', ...args],
      { ...process.env, GOODTIME_API_TARGET: backend });
    await waitReady(frontend, vite);
  }
  console.log(`Astralis is ready at ${frontend}/`);
}

function stop() {
  for (const child of children) child.kill();
}
process.once('SIGINT', stop);
process.once('SIGTERM', stop);

try {
  await start();
} catch (error) {
  console.error(`Astralis could not start. ${error.message}`);
  stop();
  process.exitCode = 1;
}
