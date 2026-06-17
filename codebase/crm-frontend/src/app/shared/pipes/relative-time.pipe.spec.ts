import { RelativeTimePipe } from './relative-time.pipe';

describe('RelativeTimePipe', () => {
  let pipe: RelativeTimePipe;

  beforeEach(() => { pipe = new RelativeTimePipe(); });

  it('returns empty string for null', () => {
    expect(pipe.transform(null)).toBe('');
  });

  it('returns empty string for undefined', () => {
    expect(pipe.transform(undefined)).toBe('');
  });

  it('returns "just now" for recent timestamp', () => {
    const now = new Date().toISOString();
    expect(pipe.transform(now)).toBe('just now');
  });

  it('returns minutes ago for 5 minutes ago', () => {
    const d = new Date(Date.now() - 5 * 60 * 1000).toISOString();
    expect(pipe.transform(d)).toBe('5m ago');
  });

  it('returns hours ago for 3 hours ago', () => {
    const d = new Date(Date.now() - 3 * 3600 * 1000).toISOString();
    expect(pipe.transform(d)).toBe('3h ago');
  });

  it('returns days ago for 2 days ago', () => {
    const d = new Date(Date.now() - 2 * 86400 * 1000).toISOString();
    expect(pipe.transform(d)).toBe('2d ago');
  });

  it('returns weeks ago for 10 days ago', () => {
    const d = new Date(Date.now() - 10 * 86400 * 1000).toISOString();
    expect(pipe.transform(d)).toBe('1w ago');
  });

  it('returns months ago for 45 days ago', () => {
    const d = new Date(Date.now() - 45 * 86400 * 1000).toISOString();
    expect(pipe.transform(d)).toBe('1mo ago');
  });

  it('returns years ago for 400 days ago', () => {
    const d = new Date(Date.now() - 400 * 86400 * 1000).toISOString();
    expect(pipe.transform(d)).toBe('1y ago');
  });

  it('accepts a Date object', () => {
    const d = new Date(Date.now() - 10 * 60 * 1000);
    expect(pipe.transform(d)).toBe('10m ago');
  });
});
