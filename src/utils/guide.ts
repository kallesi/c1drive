import type { Data } from './pids'
export type Metric = keyof Data
type Band = [upper: number, label: string, explanation: string]
type Guide = {
  title: string
  unit: string
  pages: string
  book: string
  bands: Band[]
  note: string
}
const trims: Band[] = [
  [
    -10,
    'Below −10% · reducing fuel',
    'The ECU is taking fuel away. If persistent, check for excess fuel, injector leakage or a biased sensor.',
  ],
  [
    10.001,
    '−10 to +10% · small correction',
    'Small corrections are common as the oxygen sensor feeds back to the ECU.',
  ],
  [
    Infinity,
    'Above +10% · adding fuel',
    'If persistent, compare idle with steady cruise. Inspect for intake leaks, low fuel delivery or sensor bias.',
  ],
]
const emissions =
  'If the emissions lamp stays on after starting, have the system checked by a qualified workshop without delay.'
export const guides: Record<Metric, Guide> = {
  coolant: {
    title: 'Coolant temperature',
    unit: '°C',
    pages: '19, 70',
    book: 'Coolant warning lamp on? “Stop as soon as it is safe to do so.” Let the engine cool. Wait at least an hour before working on the cooling system. Never open a hot cap. The fan can start with the key removed.',
    note: 'OBD measures temperature, not fluid level. Follow the factory warning lamp at any reading.',
    bands: [
      [
        75,
        'Below 75 °C · cool',
        'Use gentle load while warming up. If it stays cool on a long drive, check sensor plausibility and thermostat operation.',
      ],
      [
        101,
        '75–100 °C · warm',
        'Watch the trend. In slow traffic, the cooling fan can cycle as airflow changes.',
      ],
      [
        106,
        '101–105 °C · elevated',
        'Reduce load. Watch for a continued rise or the factory warning lamp. A brief rise alone does not establish a fault.',
      ],
      [
        Infinity,
        '106 °C or above · high',
        'Stop safely if it keeps rising, the warning lamp comes on or you see steam. Switch off and let it cool. Seek assistance for persistent overheating.',
      ],
    ],
  },
  volts: {
    title: 'Battery voltage',
    unit: 'V',
    pages: '20, 71',
    book: 'The charge lamp should go out after the engine starts. If it stays lit, have the charging circuit checked. Loose terminals or a slack or broken alternator belt are possible causes.',
    note: 'ATRV samples voltage at the adapter. A running engine, cranking, temperature and electrical loads change the reading. Voltage alone cannot establish battery health or charge percentage.',
    bands: [
      [
        12,
        'Below 12.0 V · low',
        'Cranking causes a brief dip. If low at rest, check charge and connections. With the engine running, verify charging promptly.',
      ],
      [
        13.2,
        '12.0–13.1 V · battery range',
        'Common with the engine off. If sustained while running, compare with a meter at the battery and check the charge lamp.',
      ],
      [
        15.001,
        '13.2–15.0 V · charging range',
        'Often seen while the alternator is supplying power. Confirm with a meter if the warning lamp stays lit.',
      ],
      [
        Infinity,
        'Above 15.0 V · high',
        'If sustained, verify at the battery and have the regulator and grounds checked.',
      ],
    ],
  },
  rpm: {
    title: 'Engine speed',
    unit: 'rpm',
    pages: '17, 86',
    book: 'Shift up when the factory rev counter enters the red zone. The 998 cc petrol engine delivers 93 Nm at 3,600 rpm and 50 kW at 6,000 rpm.',
    note: 'Peak power is not a rev limit. The dashboard’s shift arrows are estimates for economy.',
    bands: [
      [
        1,
        '0 rpm · stopped',
        'With ignition on and engine off, zero is expected.',
      ],
      [
        1200,
        '1–1,199 rpm · low',
        'Typical of idle. If the engine shudders under load, select a lower gear when safe.',
      ],
      [
        3600,
        '1,200–3,599 rpm · moderate',
        'Consider road speed and load. A steady cruise generally requires less torque than climbing.',
      ],
      [
        6000,
        '3,600–5,999 rpm · upper range',
        'Above the peak torque speed, noise and fuel use may increase. Watch the factory tachometer.',
      ],
      [
        Infinity,
        '6,000 rpm or higher · high',
        'Near or above the rated power peak. Avoid sustained high revs. Follow the factory red zone.',
      ],
    ],
  },
  speed: {
    title: 'Road speed',
    unit: 'km/h',
    pages: '16, 17',
    book: 'Use the instrument-panel speedometer. For the manual gearbox, select reverse only when stationary with the engine idling.',
    note: 'The ECU reports whole km/h. Units on this guide use the raw measurement. The gear estimate cannot distinguish reverse or clutch position.',
    bands: [
      [
        1,
        '0 km/h · stationary',
        'Confirm the car has stopped and secure it before using the menus.',
      ],
      [
        5,
        '1–4 km/h · creeping',
        'Speed resolution is coarse here. The app suspends gear estimation at very low speed.',
      ],
      [
        Infinity,
        '5 km/h or more · moving',
        'OBD readings can lag. Use the factory speedometer and observe local speed limits.',
      ],
    ],
  },
  load: {
    title: 'Calculated engine load',
    unit: '%',
    pages: '86',
    book: 'The 1.0 petrol engine has a five-speed manual option. Rated maximum torque is 93 Nm at 3,600 rpm.',
    note: 'Calculated load is an ECU estimate. It is not a direct measurement of torque or engine wear.',
    bands: [
      [
        30,
        'Below 30% · light',
        'Low demand is common at warm idle and on gentle descents. Accessories can raise idle load.',
      ],
      [
        75,
        '30–74% · moderate',
        'Cruising, hills and acceleration change the airflow the engine needs. Compare similar speeds and gears.',
      ],
      [
        Infinity,
        '75% or more · heavy',
        'Often expected during acceleration. If the engine struggles at low rpm, reduce demand or shift down safely.',
      ],
    ],
  },
  throttle: {
    title: 'Throttle position',
    unit: '%',
    pages: '17, 86',
    book: 'Watch the factory rev counter under acceleration. Shift up when it reaches the red zone. Peak power is 50 kW at 6,000 rpm.',
    note: 'PID 11 measures throttle opening. It can read above zero at idle and below 100% at full travel. It does not measure pedal force.',
    bands: [
      [
        20,
        'Below 20% · small opening',
        'Common near idle. Check that the value returns consistently after releasing the pedal.',
      ],
      [
        65,
        '20–64% · part opening',
        'A smooth change with demand is typical. Compare with engine speed and load.',
      ],
      [
        Infinity,
        '65% or more · large opening',
        'Common under strong acceleration. An unexpected sustained reading with poor response warrants inspection.',
      ],
    ],
  },
  intake: {
    title: 'Intake air temperature',
    unit: '°C',
    pages: '71',
    book: 'Replace the air filter regularly. In dusty conditions the handbook calls for twice the usual replacement frequency.',
    note: 'Compare with ambient temperature after an overnight cold soak. This reading alone cannot identify a clogged air filter.',
    bands: [
      [
        0,
        'Below 0 °C · cold',
        'Plausible in freezing weather. A fixed −40 °C in warm conditions can indicate a sensor or wiring problem.',
      ],
      [
        45,
        '0–44 °C · moderate',
        'Intake air can be warmer than ambient due to heat from the engine bay.',
      ],
      [
        Infinity,
        '45 °C or higher · warm air',
        'Heat soak after idling is common. If the reading remains implausible after airflow returns, check the sensor.',
      ],
    ],
  },
  short: {
    title: 'Short-term fuel trim',
    unit: '%',
    pages: '20',
    book: emissions,
    bands: trims,
    note: 'Short-term trim responds quickly. Compare several warm, closed-loop samples. Ignore brief swings during cold starts, acceleration and fuel cut.',
  },
  long: {
    title: 'Long-term fuel trim',
    unit: '%',
    pages: '20, 86',
    book:
      emissions +
      ' The petrol engine uses unleaded fuel and a catalytic converter.',
    bands: trims,
    note: 'Long-term trim is learned over time. Compare both trims at the same warm operating point. Check stored codes before replacing parts.',
  },
}
export function bandFor(key: Metric, value?: number) {
  if (value == null || !Number.isFinite(value)) return -1
  const shown = Number(
    value.toFixed(['volts', 'short', 'long'].includes(key) ? 1 : 0),
  )
  return guides[key].bands.findIndex(([limit]) => shown < limit)
}
