import React, { useState, useEffect } from 'react'
import { View, Text, StatusBar } from 'react-native'
import { Dashboard } from './src/screens/Dashboard'
import { Settings } from './src/screens/Settings'
import { LiveGraphs } from './src/screens/LiveGraphs'
import { FaultCodes } from './src/screens/FaultCodes'
import { BottomNav, tabs } from './src/components/BottomNav'
import { ui, Icon, cyan, bg, muted, useScale, red } from './src/components/ui'
import { useSettings, useLive, restore } from './src/store'
import { obd } from './src/services/obd2/OBD2Service'
const screens = [Dashboard, LiveGraphs, FaultCodes, Settings]
function Clock() {
  const [now, set] = useState(new Date())
  useEffect(() => {
    const timer = setInterval(() => set(new Date()), 10000)
    return () => clearInterval(timer)
  }, [])
  return (
    <Text style={[ui.number, { fontSize: 16 * useScale() }]}>
      {now.toTimeString().slice(0, 5)}
    </Text>
  )
}
export default function App() {
  const [tab, set] = useState(0),
    [ready, show] = useState(false),
    s = useScale()
  const Screen = screens[tab]
  const hot = useLive((x) => (x.data.coolant || 0) > 100)
  useEffect(() => {
    restore()
      .catch(() => {})
      .then(() => {
        const { mode, auto, address } = useSettings.getState()
        if (mode === 'Simulator' || auto) obd.start(mode, address)
        show(true)
      })
    return () => obd.stop()
  }, [])
  return (
    <View style={[ui.fill, { backgroundColor: bg }]}>
      <StatusBar hidden />
      <View style={[ui.between, { paddingHorizontal: 21 * s, height: 60 * s }]}>
        <View style={[ui.row, { gap: 11 * s }]}>
          <Icon name="logo" color={cyan} size={29 * s} />
          <Text style={[ui.title, { fontSize: 19 * s, letterSpacing: 1.2 }]}>
            CITROËN C1
          </Text>
          <Text style={{ color: muted, fontSize: 14 * s }}>
            2010 / 1.0 12V / 5MT
          </Text>
        </View>
        <View style={[ui.row, { gap: 20 * s }]}>
          <Text
            style={{
              color: hot ? red : muted,
              fontSize: 14 * s,
              fontWeight: '600',
            }}
          >
            {hot ? 'HIGH COOLANT TEMP' : tabs[tab]}
          </Text>
          <Clock />
        </View>
      </View>
      <View
        style={[ui.fill, { paddingHorizontal: 14 * s, paddingBottom: 14 * s }]}
      >
        {ready && <Screen />}
      </View>
      <BottomNav tab={tab} set={set} />
    </View>
  )
}
