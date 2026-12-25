import React, { useState } from 'react'
import { View, Text, ScrollView, Switch } from 'react-native'
import { save, useSettings, useLive, Mode } from '../store'
import { ui, Button, useScale, cyan, muted, amber } from '../components/ui'
import { obd } from '../services/obd2/OBD2Service'
export function Settings() {
  const s = useScale(),
    settings = useSettings(),
    { mode, address, auto, lite, mph, eco, scale } = settings
  const status = useLive((x) => x.status),
    online = useLive((x) => x.online)
  const [type, select] = useState<Mode>(mode === 'Simulator' ? 'Classic' : mode)
  const [message, setMessage] = useState(''),
    [busy, set] = useState(false)
  const [list, devices] = useState<{ id: string; name: string }[]>([])
  async function search() {
    set(true)
    devices([])
    setMessage('')
    try {
      const found = await obd.devices(type)
      devices(found)
      if (!found.length) setMessage('No adapters found.')
    } catch (e) {
      setMessage(String(e))
    } finally {
      set(false)
    }
  }
  return (
    <View style={[ui.fill, { flexDirection: 'row', gap: 12 * s }]}>
      <ScrollView
        style={[ui.panel, ui.fill]}
        contentContainerStyle={{ padding: 18 * s, gap: 12 * s }}
      >
        <Text style={ui.title}>OBD2 connection</Text>
        <Text style={{ color: online ? cyan : amber }}>
          {status}
          {online && mode !== 'Simulator' ? '  ·  ' + address : ''}
        </Text>
        <View style={[ui.row, { gap: 7 }]}>
          {(['Classic', 'BLE'] as const).map((m) => (
            <Button
              label={m}
              key={m}
              active={m === type}
              disabled={busy}
              onPress={() => {
                select(m)
                devices([])
                setMessage('')
              }}
            />
          ))}
          <Button
            label={
              busy ? 'Looking…' : type === 'BLE' ? 'Scan BLE' : 'Paired devices'
            }
            disabled={busy}
            onPress={search}
          />
        </View>
        <Text style={ui.label}>
          {type === 'BLE'
            ? 'Power the adapter and enable Bluetooth. Scan for 6 seconds.'
            : 'Pair your ELM327 in Android Bluetooth settings first.'}
        </Text>
        {!!message && <Text style={{ color: amber }}>{message}</Text>}
        {list.map((d) => (
          <Button
            key={d.id}
            label={(d.name || 'Adapter') + ' · ' + d.id}
            onPress={() => {
              devices([])
              obd.start(type, d.id)
            }}
          />
        ))}
        {mode === type && !!address && !online && (
          <Button
            label={'Connect ' + address}
            onPress={() => obd.start(type, address)}
          />
        )}
        <View style={[ui.row, { gap: 6 }]}>
          <Button
            label="Simulator"
            active={mode === 'Simulator' && online}
            onPress={() => obd.start('Simulator')}
          />
          <Button label="Disconnect" onPress={() => obd.stop()} />
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Auto-connect on launch</Text>
          <Switch value={auto} onValueChange={(auto) => save({ auto })} />
        </View>
      </ScrollView>
      <ScrollView
        style={[ui.panel, ui.fill]}
        contentContainerStyle={{ padding: 18 * s, gap: 12 * s }}
      >
        <Text style={ui.title}>Display &amp; gearing</Text>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Speed</Text>
          <View style={[ui.row, { gap: 5 }]}>
            <Button
              label="km/h"
              active={!mph}
              onPress={() => save({ mph: false })}
            />
            <Button
              label="mph"
              active={mph}
              onPress={() => save({ mph: true })}
            />
          </View>
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>2D Lite mode</Text>
          <Switch value={lite} onValueChange={(lite) => save({ lite })} />
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Eco shift arrows</Text>
          <Switch value={eco} onValueChange={(eco) => save({ eco })} />
        </View>
        <Text style={{ color: muted }}>
          Gear calibration · speed per 1,000 RPM
        </Text>
        <View style={[ui.row, { gap: 10 * s }]}>
          <Button
            label="−"
            onPress={() => save({ scale: Math.max(0.75, scale - 0.01) })}
          />
          <Text style={ui.number}>{Math.round(scale * 100)}%</Text>
          <Button
            label="+"
            onPress={() => save({ scale: Math.min(1.25, scale + 0.01) })}
          />
          <Button label="Reset" onPress={() => save({ scale: 1 })} />
        </View>
        <Text style={ui.label}>
          Gear is estimated. A disengaged clutch or coasting can give a false
          reading.
        </Text>
      </ScrollView>
    </View>
  )
}
