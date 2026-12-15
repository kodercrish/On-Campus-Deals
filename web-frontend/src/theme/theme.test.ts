import { describe, expect, it } from 'vitest';

// The theme is the one place colours are written down. This keeps it that way.
const COLOUR = /#[0-9a-fA-F]{3,8}\b|\b(?:rgb|rgba|hsl|hsla|oklch)\(/;

const sources = import.meta.glob<string>(['../**/*.css', '../**/*.ts', '../**/*.tsx', '!../**/*.test.*', '!../theme/**'], {
  query: '?raw',
  import: 'default',
  eager: true,
});

describe('theme', () => {
  it('has found the source files', () => {
    expect(Object.keys(sources).length).toBeGreaterThan(40);
  });

  it('is the only file with colours in it', () => {
    const offenders = Object.entries(sources).flatMap(([path, text]) =>
      text
        .split('\n')
        .map((line, index) => ({ line, at: `${path}:${index + 1}` }))
        .filter(({ line }) => COLOUR.test(line))
        .map(({ at, line }) => `${at}  ${line.trim()}`),
    );

    expect(offenders).toEqual([]);
  });
});
