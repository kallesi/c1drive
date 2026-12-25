import React, { memo, useRef, useEffect, useState } from 'react'
import { View, Text } from 'react-native'
import Svg, {
  Path,
  Text as Label,
  Line,
  Defs,
  LinearGradient,
  Stop,
} from 'react-native-svg'
import { useLive, useSettings } from '../store'
import { gear, shift } from '../utils/gear'
import { green, muted, red, ui } from './ui'
const point = (i: number, r: number) => {
  const a = ((145 + (250 * i) / 70) * Math.PI) / 180
  return [160 + r * Math.cos(a), 160 + r * Math.sin(a)]
}
const arc = (a: number, b: number) =>
  'M' +
  point(a, 148).join(' ') +
  ' A148 148 0 ' +
  (b - a > 50 ? 1 : 0) +
  ' 1 ' +
  point(b, 148).join(' ')
function Sweep({ rpm }: { rpm: number }) {
  const target = Math.min(70, rpm / 100)
  const position = useRef(target)
  const [shown, draw] = useState(target)
  useEffect(() => {
    const from = position.current
    if (Math.abs(target - from) < 0.3) {
      position.current = target
      draw(target)
      return
    }
    let frame: number
    const start = Date.now()
    const tick = () => {
      const t = Math.min(1, (Date.now() - start + 16) / 135)
      position.current = from + (target - from) * t
      draw(position.current)
      if (t < 1) frame = requestAnimationFrame(tick)
    }
    tick()
    return () => {
      if (frame) cancelAnimationFrame(frame)
    }
  }, [target])
  return shown > 0 ? (
    <Path
      d={arc(0, shown)}
      stroke={shown > 60 ? red : 'url(#dial)'}
      fill="none"
      strokeWidth={8}
      strokeLinecap="round"
    />
  ) : null
}
const Scale = memo(function Scale() {
  return (
    <>
      {Array.from({ length: 71 }, (_, i) => {
        const [x, y] = point(i, 137),
          [u, v] = point(i, i % 10 === 0 ? 125 : 132),
          [tx, ty] = point(i, 111)
        return (
          <React.Fragment key={i}>
            <Line
              x1={x}
              y1={y}
              x2={u}
              y2={v}
              stroke={i >= 60 ? red : i % 10 === 0 ? '#cdd4df' : '#474953'}
              strokeWidth={i % 10 === 0 ? 2 : 1}
            />
            {i % 10 === 0 && (
              <Label
                x={tx}
                y={ty + 5}
                fill={i >= 60 ? red : muted}
                textAnchor="middle"
                fontSize={15}
              >
                {i / 10}
              </Label>
            )}
          </React.Fragment>
        )
      })}
    </>
  )
})
export function GearIndicator({
  s,
  rpm,
  speed,
}: {
  s: number
  rpm?: number
  speed?: number
}) {
  const { scale, eco, accent: cyan } = useSettings()
  const g = speed == null || rpm == null ? '–' : gear(speed, rpm, scale)
  return (
    <View style={[ui.row, { gap: 9 * s }]}>
      <Text style={{ color: muted, fontSize: 12 * s, letterSpacing: 1 }}>
        GEAR
      </Text>
      <View
        style={[
          ui.center,
          {
            width: 45 * s,
            height: 43 * s,
            borderRadius: 12 * s,
            backgroundColor: cyan + '22',
          },
        ]}
      >
        <Text style={{ color: cyan, fontWeight: '600', fontSize: 28 * s }}>
          {g}
        </Text>
      </View>
      {eco && (
        <Text style={{ color: green, fontSize: 24 * s, width: 20 * s }}>
          {shift(g, rpm || 0)}
        </Text>
      )}
    </View>
  )
}
export function RpmArc() {
  const cyan = useSettings((x) => x.accent)
  const { rpm, speed } = useLive((x) => x.data),
    mph = useSettings((x) => x.mph)
  const [s, set] = useState(1)

  return (
    <View
      style={[ui.fill, ui.center]}
      onLayout={({ nativeEvent: { layout } }) =>
        set(Math.min(layout.width / 330, layout.height / 356))
      }
    >
      <View style={{ width: s * 320, height: s * 346, alignItems: 'center' }}>
        <Svg width={320 * s} height={320 * s} viewBox="0 0 320 320">
          <Defs>
            <LinearGradient id="dial" x1="0%" y1="0%" x2="95%" y2="0%">
              <Stop offset="0" stopColor="#007aef" />
              <Stop offset="0.54" stopColor={cyan} />
              <Stop offset="1" stopColor="#acfbff" />
            </LinearGradient>
          </Defs>
          <Path
            d={arc(0, 70)}
            stroke="#2b2d36"
            strokeWidth={8}
            fill="none"
            strokeLinecap="round"
          />
          <Path
            d={arc(60, 70)}
            stroke="#742d34"
            strokeWidth={8}
            fill="none"
            strokeLinecap="round"
          />
          <Sweep rpm={rpm || 0} />
          <Scale />
        </Svg>
        <View style={[ui.center, { position: 'absolute', top: s * 93 }]}>
          <Text style={{ fontSize: s * 11, letterSpacing: 1.6, color: muted }}>
            RPM × 1000
          </Text>
          <Text
            style={[
              ui.number,
              {
                fontSize: s * 85,
                letterSpacing: -4 * s,
                lineHeight: 96 * s,
                includeFontPadding: false,
              },
            ]}
          >
            {speed == null ? '–' : Math.round(speed * (mph ? 0.621371 : 1))}
          </Text>
          <Text style={{ fontSize: 17 * s, color: muted }}>
            {mph ? 'mph' : 'km/h'}
          </Text>
          <View style={[ui.row, { marginTop: 16 * s, gap: 6 * s }]}>
            <Text style={[ui.number, { fontSize: 24 * s, color: cyan }]}>
              {rpm == null ? '–' : Math.round(rpm)}
            </Text>
            <Text style={{ color: muted, fontSize: 13 * s }}>RPM</Text>
          </View>
          <View style={{ height: 20 * s }} />
          <GearIndicator {...{ s, rpm, speed }} />
        </View>
      </View>
    </View>
  )
}
