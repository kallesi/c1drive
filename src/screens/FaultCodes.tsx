import React, { useState } from 'react'
import { View, Text, Alert, ScrollView } from 'react-native'
import { obd } from '../services/obd2/OBD2Service'
import { dictionary } from '../services/obd2/dictionary'
import { useLive, useSettings } from '../store'
import { ui, Button, amber, useScale } from '../components/ui'
export function FaultCodes() {
  const codes = useLive((x) => x.codes),
    online = useLive((x) => x.online),
    hot = useLive((x) => x.hot),
    sim = useSettings((x) => x.mode === 'Simulator')
  const s = useScale(),
    [busy, set] = useState(false)
  async function run(clear = false) {
    set(true)
    try {
      await obd.read(clear)
    } catch (e) {
      Alert.alert('Diagnostics', String(e))
    } finally {
      set(false)
    }
  }
  return (
    <ScrollView
      style={[ui.fill, ui.panel]}
      contentContainerStyle={{ padding: 20 * s, gap: 17 * s }}
    >
      <View style={ui.between}>
        <Text style={ui.title}>Stored codes</Text>
        <View style={[ui.row, { gap: 8 }]}>
          <Button
            label={busy ? 'Scanning…' : 'Read codes'}
            active
            disabled={busy || !online}
            onPress={() => run()}
          />
          <Button
            label="Clear codes"
            danger
            disabled={busy || !codes?.length}
            onPress={() =>
              Alert.alert(
                'Clear stored codes?',
                sim
                  ? 'Reset the simulated fault?'
                  : 'This erases stored emissions codes, freeze frames and readiness monitors. Park with the engine off and ignition on.',
                [
                  { text: 'Cancel' },
                  { text: 'Clear', onPress: () => run(true) },
                ],
              )
            }
          />
        </View>
      </View>
      {sim && online && (
        <Button
          label={hot ? 'End overheating test' : 'Simulate overheating + P0217'}
          active={hot}
          onPress={() => obd.trigger(!hot)}
        />
      )}
      {!codes?.length && (
        <Text style={ui.label}>
          {!online
            ? 'Connect an adapter in Settings.'
            : codes
              ? 'No stored trouble codes.'
              : 'Run a scan to check for stored codes.'}
        </Text>
      )}
      {codes?.map((code) => (
        <View
          key={code}
          style={[
            ui.row,
            {
              gap: 22,
              padding: 15,
              backgroundColor: '#202027',
              borderRadius: 12,
            },
          ]}
        >
          <Text style={[ui.title, { color: amber }]}>{code}</Text>
          <Text style={{ color: 'white', flex: 1, fontSize: 16 }}>
            {dictionary[code] ||
              'Refer to the vehicle service manual for this code.'}
          </Text>
        </View>
      ))}
    </ScrollView>
  )
}
