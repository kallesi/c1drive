import { launch } from '../components/Launcher'
import React, { useState } from 'react'
import { View, Text, ScrollView, Switch, Pressable } from 'react-native'
import { save, useSettings, useLive, Mode } from '../store'
import { ui, Button, useScale, cyan, muted, amber } from '../components/ui'
import { obd } from '../services/obd2/OBD2Service'
import { ColorPicker } from '../components/ColorPicker'
import { NativeModules, AppState } from 'react-native'
export function Settings() {
  const requesting = React.useRef(false)
  React.useEffect(() => {
    async function check() {
      const allowed = await NativeModules.Drive.canFloat()
      if (!allowed && useSettings.getState().overlay) save({ overlay: false })
      if (requesting.current && allowed) save({ overlay: true })
      requesting.current = false
    }
    void check()
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') void check()
    })
    return () => sub.remove()
  }, [])
  const s = useScale(),
    settings = useSettings(),
    { mode, address, auto, lite, mph, eco, scale } = settings
  const status = useLive((x) => x.status),
    online = useLive((x) => x.online)
  const [type, select] = useState<Mode>(
    mode === 'Simulator' || mode === 'Offline' ? 'USB' : mode,
  )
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
          {(['USB', 'Classic', 'BLE'] as const).map((m) => (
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
              busy
                ? '…'
                : type === 'USB'
                  ? 'Detect'
                  : type === 'BLE'
                    ? 'Scan'
                    : 'Paired'
            }
            disabled={busy}
            onPress={search}
          />
        </View>
        <Text style={ui.label}>
          {type === 'USB'
            ? 'Plug a USB serial ELM327 into a host port. Choose its baud rate and tap Detect.'
            : type === 'BLE'
              ? 'Power the adapter and enable Bluetooth. Scan for 6 seconds.'
              : 'Pair your ELM327 in Android Bluetooth settings first.'}
        </Text>
        {type === 'USB' && (
          <View style={[ui.row, { gap: 6 }]}>
            {[9600, 38400, 57600, 115200].map((baud) => (
              <Button
                key={baud}
                label={String(baud)}
                onPress={() => save({ baud })}
                active={settings.baud === baud}
              />
            ))}
          </View>
        )}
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
          <Button
            label="Disconnect"
            onPress={() => {
              obd.stop()
              if (mode === 'Simulator') save({ mode: 'Offline' })
            }}
          />
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Auto-connect adapter</Text>
          <Switch value={auto} onValueChange={(auto) => save({ auto })} />
        </View>
      </ScrollView>
      <ScrollView
        style={[ui.panel, ui.fill]}
        contentContainerStyle={{ padding: 18 * s, gap: 12 * s }}
      >
        <Text style={ui.title}>Home &amp; display</Text>
        <View style={[ui.row, { gap: 8 }]}>
          <Button
            active
            label="Default Home app"
            onPress={() => launch('home')}
          />
          <Button label="Android settings" onPress={() => launch('settings')} />
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Floating gauge · primary app</Text>
          <Switch
            value={settings.overlay}
            onValueChange={async (overlay) => {
              if (!overlay || (await NativeModules.Drive.canFloat())) {
                save({ overlay })
                return
              }
              requesting.current = true
              await launch('overlay')
            }}
          />
        </View>
        <Text style={ui.label}>
          Allow display over other apps, then open CPLink or your chosen app
          here. Drag to move. Tap × or return to C1 Drive to close.
        </Text>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>12-hour clock</Text>
          <Switch
            value={settings.hours12}
            onValueChange={(hours12) => save({ hours12 })}
          />
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Vehicle</Text>
          <View style={[ui.row, { gap: 6 * s }]}>
            {(['C1', 'Aygo', '107'] as const).map((vehicle) => (
              <Button
                key={vehicle}
                label={vehicle}
                active={settings.vehicle === vehicle}
                onPress={() => save({ vehicle })}
              />
            ))}
          </View>
        </View>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>Body style</Text>
          <View style={[ui.row, { gap: 6 * s }]}>
            {([3, 5] as const).map((doors) => (
              <Button
                key={doors}
                active={settings.doors === doors}
                label={doors + ' doors'}
                onPress={() => save({ doors })}
              />
            ))}
          </View>
        </View>
        {(['accent', 'paint'] as const).map((field) => (
          <View key={field} style={ui.between}>
            <Text style={{ color: 'white' }}>
              {field === 'accent' ? 'Accent' : 'Body paint'}
            </Text>
            <View style={[ui.row, { gap: 7 * s }]}>
              {(field === 'accent'
                ? ['#00D1FF', '#58E4AB', '#FFB94D', '#BE9AFF', '#FF7994']
                : ['#2477CC', '#E8EDF2', '#D83A43', '#343A46', '#83B6D7']
              ).map((c) => (
                <Pressable
                  accessibilityLabel={field + ' ' + c}
                  key={c}
                  onPress={() => save({ [field]: c })}
                  style={[
                    ui.center,
                    {
                      height: 35 * s,
                      width: 35 * s,
                      borderRadius: 30,
                      borderWidth: 2,
                      borderColor:
                        c === settings[field] ? 'white' : 'transparent',
                    },
                  ]}
                >
                  <View
                    style={{
                      width: 24 * s,
                      height: 24 * s,
                      backgroundColor: c,
                      borderRadius: 20,
                    }}
                  />
                </Pressable>
              ))}
              <ColorPicker field={field} />
            </View>
          </View>
        ))}
        <Text style={ui.title}>Driving</Text>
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
          <Text style={{ color: 'white' }}>Compatibility 3D · no OpenGL</Text>
          <Switch value={settings.software} onValueChange={(software) => save({ software, lite: false })}/>
        </View>
        <Text style={{color: muted}}>Use compatibility mode if the car stays flat. Turn it off for animated wheels and GPU effects.</Text>
        <View style={ui.between}>
          <Text style={{ color: 'white' }}>High resolution · 4× SSAA</Text>
          <Switch
            disabled={settings.software}
            value={settings.high && !settings.software}
            onValueChange={(high) => save({ high })}
          />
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
        <Text style={ui.label}>
          3D model adapted from Citroen C1 by 3DDomino · Sketchfab · CC BY 4.0 ·
          modified bodywork, materials and wheels. https://skfb.ly · Model
          334053c217c749c2ab12f664050c9435 ·
          creativecommons.org/licenses/by/4.0/
        </Text>
      </ScrollView>
    </View>
  )
}
