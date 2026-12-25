import React, { useState } from 'react'
import { View, Text, ScrollView } from 'react-native'
import Svg, { Path, Defs, LinearGradient, Stop } from 'react-native-svg'
import { useLive, useSettings } from '../store'
import { ui, muted, Button, useScale } from '../components/ui'
import { metrics } from '../components/Telemetry'
import { ReadingGuide } from '../components/ReadingGuide'
export function LiveGraphs() {
  const [open, show] = useState(false)
  const cyan = useSettings((x) => x.accent)
  const history = useLive((x) => x.history),
    mph = useSettings((x) => x.mph),
    s = useScale()
  const [selected, select] = useState(0)
  const all = [
    ['rpm', 'Engine speed', 'RPM', 7000],
    ['speed', 'Speed', mph ? 'mph' : 'km/h', mph ? 110 : 175],
    ...metrics,
  ] as const
  const [key, name, unit, max] = all[selected],
    min = selected >= 7 ? -25 : 0
  const values = history.map((row) => {
    const v = row[key]
    return v == null ? undefined : v * (key === 'speed' && mph ? 0.621371 : 1)
  })
  const current = values[values.length - 1]
  let line = '',
    fill = '',
    first = 0
  values.forEach((v, i) => {
    if (v == null) return
    const x = ((120 - values.length + i) * 800) / 119,
      y = Math.max(0, Math.min(220, (220 * (max - v)) / (max - min)))
    if (values[i - 1] == null) first = x
    const part = (values[i - 1] == null ? 'M' : 'L') + x + ' ' + y
    line += part
    fill += part
    if (values[i + 1] == null) fill += 'L' + x + ' 220L' + first + ' 220Z'
  })
  return (
    <View style={[ui.panel, ui.fill, { padding: 18 * s, gap: 12 * s }]}>
      <View style={[ui.between]}>
        {open && <ReadingGuide metric={key} close={() => show(false)} />}
        <View style={[ui.row, { gap: 16 * s }]}>
          <Text style={ui.title}>{name}</Text>
          <Button label="Reading guide" active onPress={() => show(true)} />
        </View>
        <Text style={[ui.number, { color: cyan, fontSize: 24 * s }]}>
          {current?.toFixed(selected >= 7 || key === 'volts' ? 1 : 0) ?? '–'}{' '}
          {unit}
        </Text>
      </View>
      <View style={{ flex: 1, flexDirection: 'row', gap: 8 }}>
        <View style={{ justifyContent: 'space-between' }}>
          {[max, (max + min) / 2, min].map((n) => (
            <Text key={n} style={ui.label}>
              {n}
            </Text>
          ))}
        </View>
        <View style={ui.fill}>
          <Svg
            width="100%"
            height="100%"
            viewBox="0 -3 800 226"
            preserveAspectRatio="none"
          >
            <Defs>
              <LinearGradient id="area" x1="0%" x2="0%" y1="0%" y2="100%">
                <Stop offset="0" stopColor={cyan} stopOpacity="0.4" />
                <Stop offset="1" stopColor={cyan} stopOpacity="0.02" />
              </LinearGradient>
            </Defs>
            <Path
              d="M0 0H800 M0 55H800 M0 110H800 M0 165H800 M0 220H800 M200 0V220 M400 0V220 M600 0V220"
              stroke="#32353f"
            />
            {!!line && (
              <>
                <Path d={fill} fill="url(#area)" />
                <Path d={line} fill="none" stroke={cyan} strokeWidth={2.5} />
              </>
            )}
          </Svg>
        </View>
      </View>
      <View style={ui.between}>
        <Text style={{ color: muted }}>Last 120 samples</Text>
        <Text style={ui.label}>Latest</Text>
      </View>
      <ScrollView
        horizontal
        style={{ flexGrow: 0 }}
        contentContainerStyle={{ gap: 7 }}
      >
        {all.map(([k, n], i) => (
          <Button
            key={k}
            label={n}
            active={i === selected}
            onPress={() => select(i)}
          />
        ))}
      </ScrollView>
    </View>
  )
}
