const target = process.env.GOODTIME_API_TARGET || 'http://127.0.0.1:8080';
const proxy = { '/api': { target } };

export default { server: { proxy }, preview: { proxy } };
