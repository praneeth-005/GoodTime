import { describe, expect, it } from 'vitest';
import { localDate, shiftDate, shiftMonth, timeLabel, validDate } from '../../src/data.js';
import { languages, nakshatraName } from '../../src/i18n.js';
import messages from '../../src/main/resources/i18n/ui.json';
import { calendarActions } from '../../src/planning.js';

describe('civil dates and calendar export', () => {
  it('handles leap days, supported limits and the date line', () => {
    expect(validDate('2000-02-29')).toBe(true);
    expect(validDate('1900-02-29')).toBe(false);
    expect(validDate('2101-01-01')).toBe(false);
    expect(shiftDate('2028-02-28', 1)).toBe('2028-02-29');
    expect(shiftMonth('2026-12', 1)).toBe('2027-01');
    const instant = new Date('2026-12-08T12:00:00Z');
    expect(localDate('Pacific/Kiritimati', instant)).toBe('2026-12-09');
    expect(localDate('Pacific/Honolulu', instant)).toBe('2026-12-08');
    expect(timeLabel(instant, 'Asia/Kolkata', '24')).toBe('17:30');
  });

  it('uses UTC instants for timing windows and exclusive end dates for festivals', () => {
    const data = markup => decodeURIComponent(markup.match(/data:text\/calendar;charset=utf-8,([^"]+)/)[1]);
    const timed = data(calendarActions({ title: 'Family, travel', from: '2026-12-08T12:00:00Z', to: '2026-12-08T13:00:00Z' }));
    expect(timed).toContain('DTSTART:20261208T120000Z\r\nDTEND:20261208T130000Z');
    expect(timed).toContain('SUMMARY:Family\\, travel');
    expect(data(calendarActions({ title: 'Diwali', date: '2028-10-17' })))
      .toContain('DTSTART;VALUE=DATE:20281017\r\nDTEND;VALUE=DATE:20281018');
  });

  it('downloads readable UTF-8 details with both local dates for a window that crosses midnight', () => {
    const plainText = markup => decodeURIComponent(markup.match(/data:text\/plain;charset=utf-8,([^"]+)/)[1]);
    const result = plainText(calendarActions({
      title: 'కార్యక్రమం', location: 'Rajahmundry, India', timezone: 'Asia/Kolkata',
      from: '2026-12-08T18:00:00Z', to: '2026-12-08T19:00:00Z',
    }, '24'));
    expect(result).toContain('కార్యక్రమం');
    expect(result).toContain('December 8, 2026 · 23:30');
    expect(result).toContain('December 9, 2026 · 00:30');
    expect(result).toContain('Asia/Kolkata\r\nRajahmundry, India');
    expect(plainText(calendarActions({ title: 'Diwali', date: '2028-10-17' })))
      .toContain('Diwali\r\nTuesday, October 17, 2028');
  });

  it('covers all interface locales and Nakshatras', () => {
    expect(Object.keys(languages)).toHaveLength(12);
    for (const code of Object.keys(languages).filter(code => code !== 'en')) {
      expect(messages['Welcome back'][code]).toBeTruthy();
      expect(messages['Daily Panchang'][code]).toBeTruthy();
      for (let number = 1; number <= 27; number++) expect(nakshatraName('missing', number, code)).not.toBe('missing');
    }
  });
});
