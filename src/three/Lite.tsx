import { useSettings } from '../store'
import React from 'react'
import Svg, {
  Path,
  G,
  Circle,
  Ellipse,
  Defs,
  LinearGradient,
  Stop,
  RadialGradient,
} from 'react-native-svg'
import { View } from 'react-native'
export function Lite({ color }: { color: string }) {
  const paint = useSettings((x) => x.paint)
  return (
    <View style={{ flex: 1 }}>
      <Svg width="100%" height="100%" viewBox="0 0 400 270">
        <Defs>
          <LinearGradient id="metal" x1="0" x2="0" y1="0%" y2="100%">
            <Stop offset="0" stopColor="#edf8ff" />
            <Stop offset="0.39" stopColor={paint} />
            <Stop offset="0.46" stopColor="#cde3f7" />
            <Stop offset="0.85" stopColor={paint} />
            <Stop offset="1" stopColor="#244569" />
          </LinearGradient>
          <RadialGradient id="shine">
            <Stop offset="0" stopColor={color} stopOpacity="0.6" />
            <Stop offset="1" stopColor={color} stopOpacity="0" />
          </RadialGradient>
        </Defs>
        {Array.from({ length: 15 }, (_, i) => (
          <Path
            key={i}
            d={`M200 119 L${i * 65 - 255} 270 M0 ${130 + i * i}H400`}
            stroke="#252934"
          />
        ))}
        <Ellipse cx="200" cy="199" rx="200" ry="55" fill="url(#shine)" />
        <Ellipse cx="198" cy="197" rx="167" ry="14" fill="#060911" />
        <Path
          d="M37 178L40 119 57 77Q64 65 96 62Q168 52 218 69L284 118Q341 127 358 148L367 178L359 188H49Z"
          fill="url(#metal)"
        />
        <Path
          d="M66 116L78 78Q123 60 207 75L267 123Z"
          fill="#152437"
          stroke="#435978"
          strokeWidth="4"
        />
        <Path
          d="M164 70L155 120M227 78L279 125"
          stroke="#abcde6"
          strokeWidth="6"
        />
        <Path
          d="M74 121L67 143L131 181H259L261 124M156 120L153 181"
          fill="none"
          stroke="#30455b"
        />
        <Path d="M110 135h17M168 135h17" stroke="#293e50" strokeWidth="4" />
        <Path d="M315 132L329 151L359 154L344 140Z" fill="#ecffff" />
        <Path d="M43 110L59 86L50 140H39Z" fill="#ef4444" />
        <Path d="M353 164H364L367 179H346Z" fill="#141b25" />
        <Ellipse cx="254" cy="121" rx="12" ry="7" fill="#456380" />
        {[99, 301].map((x) => (
          <G key={x} transform={`translate(${x},178)`}>
            <Circle r="34" fill="#101219" stroke="#527598" strokeWidth="3" />
            <Circle r="21" fill="#222b37" stroke="#c3d6e1" strokeWidth="3" />
            {[0, 60, 120, 180, 240, 300].map((a) => (
              <Path
                key={a}
                transform={`rotate(${a})`}
                d="M-3 0L-5 20H3L4 0Z"
                fill="#a5bbd0"
              />
            ))}
            <Circle r="5" fill="#516479" />
          </G>
        ))}
      </Svg>
    </View>
  )
}
