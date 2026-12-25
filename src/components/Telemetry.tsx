import React from 'react'
import { ReadingGuide } from './ReadingGuide'
import type { Metric } from '../utils/guide'
import { View, Text, Pressable } from 'react-native'
import { useLive, useSettings } from '../store'
import { Icon, ui, useScale, muted, amber, green, red } from './ui'
export const metrics = [
  ['coolant', 'Coolant', '°C', 120],
  ['volts', 'Battery', 'V', 16],
  ['load', 'Engine load', '%', 100],
  ['throttle', 'Throttle', '%', 100],
  ['intake', 'Intake air', '°C', 80],
  ['short', 'Short fuel trim', '%', 25],
  ['long', 'Long fuel trim', '%', 25],
] as const
export function Telemetry() {
  const [detail, show] = React.useState<Metric>()
  const cyan = useSettings((x) => x.accent)
  const data = useLive((x) => x.data),
    s = useScale()
  return (
    <View
      style={[
        ui.panel,
        { flex: 27, paddingHorizontal: 17 * s, paddingVertical: 5 * s },
      ]}
    >
      {detail && <ReadingGuide metric={detail} close={() => show(undefined)} />}
      {metrics.map(([key, name, unit, max], i) => {
        const v = data[key],
          trim = i >= 5
        const color =
          v == null
            ? muted
            : i === 0
              ? v >= 106
                ? red
                : v > 100
                  ? amber
                  : v >= 75
                    ? green
                    : cyan
              : i === 1
                ? v < 12 || v > 15
                  ? amber
                  : green
                : trim && Math.abs(v) > 10
                  ? amber
                  : cyan
        return (
          <Pressable
            accessibilityRole="button"
            accessibilityLabel={name + ' reading guide'}
            onPress={() => show(key)}
            key={key}
            style={[
              ui.row,
              {
                flex: 1,
                borderTopWidth: i ? 1 : 0,
                borderColor: '#23242c',
                gap: 10 * s,
              },
            ]}
          >
            <Icon name={key} color={color} size={21 * s} />
            <View style={{ flex: 1, gap: 7 * s }}>
              <Text style={{ color: '#ccd0d8', fontSize: 14 * s }}>{name}</Text>
              <View
                style={{
                  height: 3 * s,
                  borderRadius: 3,
                  backgroundColor: '#30313a',
                }}
              >
                {v != null && (
                  <View
                    style={{
                      height: '100%',
                      borderRadius: 3,
                      backgroundColor: color,
                      width: (Math.min(
                        100,
                        Math.max(
                          0,
                          trim ? 50 + (50 * v) / max : (100 * v) / max,
                        ),
                      ) + '%') as `${number}%`,
                    }}
                  />
                )}
              </View>
            </View>
            <View
              style={[
                ui.row,
                { gap: 4 * s, justifyContent: 'flex-end', minWidth: 77 * s },
              ]}
            >
              <Text
                style={[
                  ui.number,
                  {
                    fontSize: 23 * s,
                    color: color === red || color === amber ? color : 'white',
                  },
                ]}
              >
                {v == null
                  ? '–'
                  : (trim && v > 0 ? '+' : '') +
                    v.toFixed(i === 1 || trim ? 1 : 0)}
              </Text>
              <Text style={{ color: muted, fontSize: 13 * s }}>{unit}</Text>
            </View>
            <Text style={{ color: muted, fontSize: 19 * s }}>›</Text>
          </Pressable>
        )
      })}
    </View>
  )
}
