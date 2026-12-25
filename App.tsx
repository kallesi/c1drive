import React, { useState, useEffect } from 'react'
import { View, Text, StatusBar, BackHandler } from 'react-native'
import { Dashboard } from './src/screens/Dashboard'
import { Settings } from './src/screens/Settings'
import { LiveGraphs } from './src/screens/LiveGraphs'
import { FaultCodes } from './src/screens/FaultCodes'
import { BottomNav } from './src/components/BottomNav'
import { ui, Icon, bg, muted, useScale, red } from './src/components/ui'
import { useSettings, useLive, restore } from './src/store'
import { obd } from './src/services/obd2/OBD2Service'
import { Panorama } from './src/components/Panorama'
import { vehicles } from './src/utils/car'
const screens = [Dashboard, LiveGraphs, FaultCodes, Settings]
import { Clock, Dock } from './src/components/Launcher'
export default function App() {
  const [tab, set] = useState(0),
    [ready, show] = useState(false),
    s = useScale()
  const vehicle = useSettings((x) => x.vehicle)
  const Screen = screens[tab]
  const online = useLive((x) => x.online),
    accent = useSettings((x) => x.accent)
  useEffect(() => {
    const back = BackHandler.addEventListener('hardwareBackPress', () => {
      if (tab) {
        set(0)
        return true
      }
      return false
    })
    return () => back.remove()
  }, [tab])
  const hot = useLive((x) => (x.data.coolant || 0) > 100)
  useEffect(() => {
    restore()
      .catch(() => {})
      .then(() => {
        const { mode, auto, address } = useSettings.getState()
        if (mode === 'USB' && auto) void obd.attached()
        else if (mode !== 'Simulator' && mode !== 'Offline' && auto)
          obd.start(mode, address)
        show(true)
      })
    return () => obd.stop()
  }, [])
  return (
    <View style={[ui.fill, { backgroundColor: bg }]}>
      <StatusBar hidden />
      {tab === 0 && <Panorama />}
      <View
        style={[
          ui.between,
          { paddingHorizontal: 21 * s, height: Math.max(46, 72 * s) },
        ]}
      >
        <View style={[ui.row, { gap: 11 * s }]}>
          <Icon
            name={vehicle === 'C1' ? 'logo' : vehicle}
            color={accent}
            size={29 * s}
          />
          <Text style={[ui.title, { fontSize: 19 * s, letterSpacing: 2 }]}>
            {vehicles[vehicle]}
          </Text>
        </View>
        <View style={[ui.row, { gap: 20 * s }]}>
          {hot ? (
            <Text style={{ color: red, fontWeight: '700' }}>
              HIGH COOLANT TEMP
            </Text>
          ) : online || tab !== 0 ? (
            <Clock />
          ) : (
            <Text style={{ color: muted, fontSize: 15 * s }}>
              2010 · 1.0 12V · 5MT
            </Text>
          )}
          <Dock home={() => set(0)} />
        </View>
      </View>
      <View
        style={[ui.fill, { paddingHorizontal: 14 * s, paddingBottom: 14 * s }]}
      >
        {ready &&
          (tab === 0 ? <Dashboard connect={() => set(3)} /> : <Screen />)}
      </View>
      <BottomNav tab={tab} set={set} />
    </View>
  )
}
