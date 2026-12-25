import React from 'react'
import { Modal, Text, View, ScrollView } from 'react-native'
import { bandFor, guides, Metric } from '../utils/guide'
import { useSettings, useLive } from '../store'
import { ui, Button, muted, useScale } from './ui'
export function ReadingGuide({
  metric,
  close,
}: {
  metric: Metric
  close: () => void
}) {
  const s = useScale(),
    { accent, mode, vehicle } = useSettings(),
    value = useLive((x) => (x.online ? x.data[metric] : undefined))
  const g = guides[metric],
    band = bandFor(metric, value)
  const copy = { fontSize: 15 * s, lineHeight: 21 * s, color: '#d8e3f2' }
  return (
    <Modal
      transparent
      statusBarTranslucent
      animationType="fade"
      onRequestClose={close}
    >
      <View
        style={[
          ui.fill,
          ui.center,
          { backgroundColor: '#010716e8', padding: 20 * s },
        ]}
      >
        <View
          style={[
            ui.panel,
            {
              width: '100%',
              height: '100%',
              padding: 20 * s,
              gap: 16 * s,
              backgroundColor: '#101b2c',
            },
          ]}
        >
          <View style={ui.between}>
            <Text style={[ui.title, { fontSize: 21 * s }]}>{g.title}</Text>
            <Text style={[ui.number, { fontSize: 21 * s, color: accent }]}>
              {value == null
                ? 'No live reading'
                : (mode === 'Simulator' ? 'SIM   ' : '') +
                  value.toFixed(
                    ['volts', 'short', 'long'].includes(metric) ? 1 : 0,
                  ) +
                  ' ' +
                  g.unit}
            </Text>
            <Button label="Close" onPress={close} />
          </View>
          <View style={{ flex: 1, flexDirection: 'row', gap: 20 * s }}>
            <ScrollView
              style={{ flex: 1.28 }}
              contentContainerStyle={{ gap: 7 * s, paddingBottom: 16 * s }}
            >
              <Text style={[copy, { color: muted }]}>
                Diagnostic guide · approximate ranges
              </Text>
              {g.bands.map(([, label, text], i) => (
                <View
                  key={label}
                  style={{
                    padding: 11 * s,
                    gap: 3 * s,
                    borderRadius: 13 * s,
                    borderWidth: 1,
                    borderColor: i === band ? accent : '#314256',
                    backgroundColor: i === band ? accent + '15' : '#162436',
                  }}
                >
                  <Text
                    style={[
                      copy,
                      {
                        color: i === band ? accent : 'white',
                        fontWeight: '700',
                      },
                    ]}
                  >
                    {i === band ? '●  ' : ''}
                    {label}
                  </Text>
                  <Text style={copy}>{text}</Text>
                </View>
              ))}
            </ScrollView>
            <ScrollView
              style={ui.fill}
              contentContainerStyle={{ gap: 11 * s, paddingBottom: 16 * s }}
            >
              <Text style={[copy, { color: accent, fontWeight: '700' }]}>
                2010 Citroën C1 handbook · p. {g.pages}
              </Text>
              <Text style={copy}>{g.book}</Text>
              {vehicle !== 'C1' && (
                <Text style={[copy, { color: '#ffd08a' }]}>
                  C1 reference only. Check your {vehicle} handbook for
                  model-specific instructions.
                </Text>
              )}
              <Text style={[copy, { color: 'white', fontWeight: '700' }]}>
                How to interpret this reading
              </Text>
              <Text style={copy}>{g.note}</Text>
              <Text style={[copy, { color: muted }]}>
                The ranges are app guidance. Always follow the car’s warning
                lamps.
              </Text>
            </ScrollView>
          </View>
        </View>
      </View>
    </Modal>
  )
}
