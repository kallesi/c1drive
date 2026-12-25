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
export function Lite({ color, preview }: { color: string; preview?: string }) {
  const five = useSettings((x) => x.doors === 5)
  const stored = useSettings((x) => x.paint),
    vehicle = useSettings((x) => x.vehicle),
    paint = preview ?? stored
  return (
    <View style={{ flex: 1 }}>
      <Svg width="100%" height="100%" viewBox="0 0 400 270">
        <Defs>
          <LinearGradient id="metal" x1="0" x2="0" y1="0%" y2="100%">
            <Stop offset="0" stopColor="#edf8ff" />
            <Stop offset="0.36" stopColor={paint} />
            <Stop offset="0.61" stopColor={paint} />
            <Stop offset="0.86" stopColor="#101e36" />
            <Stop offset="1" stopColor={paint} />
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
        <Path d="M204 62L159 32" stroke="#1b2533" strokeWidth="1.5" />
        <Path
          d="M32 169L41 136Q45 101 70 72Q115 55 193 59Q237 60 290 107Q344 118 360 148L370 179Q371 188 357 188H46Q32 186 32 169Z"
          fill="url(#metal)"
        />
        <Path d="M81 75L53 64L61 77L73 81" fill={paint} />
        <Path
          d={
            five
              ? 'M163 68Q124 68 101 77Q91 81 100 96Q104 107 120 108L170 113Z'
              : 'M147 69Q120 68 99 78Q88 83 105 102Q115 108 154 112Z'
          }
          fill="#192435"
          stroke="#111927"
          strokeWidth="2"
        />
        <Path
          d={
            five
              ? 'M178 70Q212 67 258 96L276 122L178 114L172 78Q171 70 178 70Z'
              : 'M155 69Q212 63 258 96L276 122L161 113Z'
          }
          fill="#50697d"
          stroke="#172231"
          strokeWidth="2.5"
        />
        <Path
          d={
            five
              ? 'M78 77Q70 137 83 145M170 112L173 179M266 121L261 178H135'
              : 'M157 111L154 179M266 121L261 178H154'
          }
          fill="none"
          stroke="#142d47"
        />
        <Path
          d="M119 148L258 154"
          stroke="#171c26"
          strokeLinecap="round"
          strokeWidth="4"
        />
        <Path d="M310 118Q344 117 353 141Q330 139 310 118Z" fill="#f3faff" />
        <Path d="M45 121L70 78L68 121Z" fill="#263241" />
        {[96, 111].map((y) => (
          <Circle
            key={y}
            cx={y === 96 ? 62 : 56}
            cy={y}
            r={y === 96 ? 5 : 7}
            fill={vehicle === 'C1' ? '#dceaf5' : '#e83a3b'}
            stroke="#677481"
            strokeWidth="2"
          />
        ))}
        {(five ? [94, 185] : [169]).map((x) => (
          <Ellipse
            key={x}
            cx={x}
            cy={x === 94 ? 122 : 128}
            rx="7"
            ry="4"
            fill={paint}
            stroke="#152336"
            strokeWidth="1.6"
          />
        ))}
        <Path
          d={
            vehicle === 'Aygo'
              ? 'M351 158H364L367 179H356Z'
              : vehicle === '107'
                ? 'M343 149H360L367 179H353Z'
                : 'M351 149H361L367 179H356Z'
          }
          fill="#141b25"
        />
        <Ellipse
          cx="251"
          cy="111"
          rx="9"
          ry="7"
          fill={paint}
          stroke="#152336"
          strokeWidth="2"
        />
        {[81, 316].map((x) => (
          <G key={x} transform={`translate(${x},178)`}>
            <Circle r="32" fill="#101219" stroke={paint} strokeWidth="3" />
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
