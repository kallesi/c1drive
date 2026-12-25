import { bandFor, guides, Metric } from '../src/utils/guide'
test.each(Object.keys(guides) as Metric[])(
  '%s guide has a source, ordered bands, and a missing-data state',
  (key) => {
    const { pages, bands } = guides[key]
    expect(pages).toMatch(/^\d+(, \d+)?$/)
    expect(bandFor(key)).toBe(-1)
    expect(bandFor(key, NaN)).toBe(-1)
    expect(bands[bands.length - 1][0]).toBe(Infinity)
    expect(
      bands.every(([limit], i) => i === 0 || limit > bands[i - 1][0]),
    ).toBe(true)
  },
)
test.each<[Metric, number, number]>([
  ['coolant', 74, 0],
  ['coolant', 75, 1],
  ['coolant', 100, 1],
  ['coolant', 101, 2],
  ['coolant', 106, 3],
  ['volts', 11.9, 0],
  ['volts', 12, 1],
  ['volts', 13.2, 2],
  ['volts', 15, 2],
  ['volts', 15.1, 3],
  ['short', -10.1, 0],
  ['short', -10, 1],
  ['long', 10, 1],
  ['long', 10.1, 2],
  ['load', 75, 2],
  ['throttle', 20, 1],
  ['intake', -40, 0],
  ['rpm', 6000, 4],
  ['speed', 0, 0],
])('%s at %s selects band %s', (key, value, band) =>
  expect(bandFor(key, value)).toBe(band),
)
