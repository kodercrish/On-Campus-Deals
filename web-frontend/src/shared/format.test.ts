import { describe, expect, it } from 'vitest';
import { initials } from './components/Avatar';
import { formatChatTime, formatDayLabel, isSameDay } from './format';

// A fixed "now" in the middle of the day, in local time.
const now = new Date(2026, 11, 14, 15, 0);
const at = (day: number, hour = 10, minute = 30) => new Date(2026, 11, day, hour, minute).toISOString();

describe('day labels', () => {
  it('says Today and Yesterday, otherwise the date', () => {
    expect(formatDayLabel(at(14), now)).toBe('Today');
    expect(formatDayLabel(at(13, 23, 59), now)).toBe('Yesterday');
    expect(formatDayLabel(at(2), now)).toMatch(/2 Dec/);
  });

  it('adds the year for something long ago', () => {
    expect(formatDayLabel(new Date(2024, 2, 5).toISOString(), now)).toMatch(/2024/);
  });
});

describe('conversation list times', () => {
  it('shows the clock for today and the day for anything older', () => {
    expect(formatChatTime(at(14), now)).toMatch(/10:30/);
    expect(formatChatTime(at(13), now)).toBe('Yesterday');
  });
});

describe('isSameDay', () => {
  it('compares calendar days, not 24 hour spans', () => {
    expect(isSameDay(at(14, 0, 5), at(14, 23, 55))).toBe(true);
    expect(isSameDay(at(13, 23, 55), at(14, 0, 5))).toBe(false);
  });
});

describe('initials', () => {
  it('uses the first and last name, or the first two letters of one name', () => {
    expect(initials('Asha Rao')).toBe('AR');
    expect(initials('Krishna Kumar Veligeti')).toBe('KV');
    expect(initials('ben')).toBe('BE');
    expect(initials('   ')).toBe('?');
  });
});
