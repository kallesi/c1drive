import React from 'react'
import { StyleSheet, View } from 'react-native'
import Svg, {
  Defs,
  LinearGradient,
  RadialGradient,
  Stop,
  Path,
  Circle,
  Rect,
} from 'react-native-svg'

// Static vector backdrop, independent of the GL frame loop.
export const Panorama = React.memo(function Panorama() {
  return (
    <View pointerEvents="none" style={StyleSheet.absoluteFill}>
      <Svg
        width="100%"
        height="100%"
        viewBox="0 0 1200 660"
        preserveAspectRatio="none"
      >
        <Defs>
          <LinearGradient id="sky" x2="0%" y2="100%">
            {[
              '#0b162a',
              '#294769',
              '#809fc1',
              '#ffc5ae',
              '#7895b4',
              '#2c4965',
              '#081320',
              '#070e19',
            ].map((stopColor, i) => (
              <Stop
                key={i}
                offset={[0, 0.18, 0.33, 0.447, 0.45, 0.53, 0.78, 1][i]}
                stopColor={stopColor}
              />
            ))}
          </LinearGradient>
          <RadialGradient id="sun">
            <Stop stopColor="#ffedc8" />
            <Stop offset="1" stopColor="#ffa479" stopOpacity="0" />
          </RadialGradient>
          <LinearGradient id="edges">
            {[0.89, 0.63, 0, 0, 0.57, 0.87].map((n, i) => (
              <Stop
                key={i}
                offset={[0, 0.18, 0.38, 0.65, 0.82, 1][i]}
                stopOpacity={n}
                stopColor="#061224"
              />
            ))}
          </LinearGradient>
        </Defs>
        <Rect width="1200" height="660" fill="url(#sky)" />
        <Circle cx="740" cy="275" r="180" fill="url(#sun)" opacity=".74" />
        <Circle cx="740" cy="265" r="21" fill="#fff5da" />
        {Array.from({ length: 43 }, (_, i) => (
          <Circle
            key={i}
            cx={(i * 247) % 1200}
            cy={10 + ((i * i * 73) % 138)}
            r={i % 3 === 0 ? 1 : 0.6}
            fill="white"
            opacity={0.25 + (i % 5) * 0.1}
          />
        ))}
        <Path
          fill="#917f94"
          opacity=".58"
          d="M0 237L230 180 360 236 421 214 479 238 537 224 627 264 674 250 702 266 755 279 825 240 865 252 964 175 1200 248V296H0Z"
        />
        <Path
          fill="#506481"
          d="M0 220L260 190 326 236 375 223 452 253 481 249 536 269 623 283 680 276 746 290 821 263 849 267 907 237 945 244 1051 193 1200 210V296H0Z"
        />
        <Path
          fill="#253e5c"
          d="M0 153L233 213 259 231 345 252 412 281 466 284 530 296H0ZM808 296L868 278 898 275 1000 223 1097 203 1200 166V296Z"
        />
        <Path
          stroke="#d3e6fb"
          opacity=".4"
          d="M0 296H1200M290 301H866M681 307H888M199 316H510M318 329H590"
        />
        <Path
          stroke="#aac7e0"
          opacity=".17"
          d="M0 364H1200M0 420H1200M0 509H1200M442 296L0 620M758 296L1200 620"
        />
        <Rect width="1200" height="660" fill="url(#edges)" />
      </Svg>
    </View>
  )
})
