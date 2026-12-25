import { useSettings } from '../store'
import React from 'react'
import {
  Text,
  StyleSheet,
  Pressable,
  View,
  useWindowDimensions,
} from 'react-native'
import Svg, { Path } from 'react-native-svg'
export const cyan = '#00D1FF',
  green = '#22C55E',
  amber = '#F59E0B',
  red = '#EF4444',
  muted = '#b5c3d6',
  card = '#141418',
  bg = '#0A0A0C'
export function useScale() {
  const { width, height } = useWindowDimensions()
  return Math.max(0.54, Math.min(width / 990, height / 565, 1.65))
}
export const ui = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center' },
  between: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  center: { alignItems: 'center', justifyContent: 'center' },
  fill: { flex: 1 },
  panel: { backgroundColor: '#111925e8', borderRadius: 21, overflow: 'hidden' },
  title: { color: 'white', fontWeight: '600', fontSize: 21 },
  label: { color: muted, fontSize: 13 },
  number: { fontVariant: ['tabular-nums'], color: 'white', fontWeight: '500' },
})
export function Button({
  label,
  onPress,
  active = false,
  danger = false,
  disabled = false,
}: {
  label: string
  onPress: () => void
  active?: boolean
  danger?: boolean
  disabled?: boolean
}) {
  const s = useScale()
  const accent = useSettings((x) => x.accent)
  return (
    <Pressable
      disabled={disabled}
      onPress={onPress}
      style={({ pressed }) => [
        ui.center,
        {
          backgroundColor: pressed
            ? '#34404a'
            : active
              ? accent + '22'
              : danger
                ? '#411d22'
                : '#26364de6',
          paddingHorizontal: 13 * s,
          minHeight: Math.max(36, 38 * s),
          borderRadius: 24,
          opacity: disabled ? 0.5 : 1,
        },
      ]}
    >
      <Text
        style={{
          color: active ? accent : danger ? '#ff8b89' : '#e5e7ee',
          fontSize: Math.max(12, 14 * s),
          fontWeight: '600',
        }}
      >
        {label}
      </Text>
    </Pressable>
  )
}
const paths = {
  Grid: 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  Phone: 'M6 4Q6 2 8 2H16Q18 2 18 4V20Q18 22 16 22H8Q6 22 6 20Z M11 19H13',
  Dashboard:
    'M3 18a10 10 0 1 1 18 0H3z M12 14l5-6 M10 15a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
  'Live Graphs': 'M2 13h5l3-9 4 16 3-10 2 3h3',
  'Fault Codes (DTC)':
    'M6 8h3V5h6v3h3l2 3h2v7h-3l-2 2H8l-3-4H3V9h3z M8 3h8 M12 11v3 M12 17v.1',
  Settings:
    'M3 6h6m4 0h8M3 12h11m4 0h3M3 18h3m4 0h11 M9 6a2 2 0 1 0 4 0a2 2 0 1 0-4 0 M14 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0 M6 18a2 2 0 1 0 4 0a2 2 0 1 0-4 0',
  coolant: 'M10 14V5a2 2 0 0 1 4 0v9a4 4 0 1 1-4 0 M12 17v-6 M17 6h3 M17 10h2',
  volts: 'M3 6h18v14H3z M6 3h3 M15 3h3 M6 13h4 M14 13h4 M16 11v4',
  load: 'M3 18a10 10 0 1 1 18 0H3z M12 14l5-6',
  throttle: 'M4 20L10 4h7l3 16z M12 8l-2 8 M15 8v8',
  intake: 'M2 8h10a3 3 0 1 0-3-3 M2 12h17a3 3 0 1 0-3-3 M3 16h10a3 3 0 1 1-3 3',
  short: 'M12 2Q5 11 5 15a7 7 0 1 0 14 0Q19 11 12 2z M9 16l2 2',
  long: 'M5 21V4h10v17 M3 21h14 M8 8h4 M15 12h2q2 0 2 3t3 0V8l-3-3',
  Aygo: 'M1 12a11 7.5 0 1 0 22 0a11 7.5 0 1 0-22 0M9 12a3 7 0 1 0 6 0a3 7 0 1 0-6 0M4 8Q5 13 12 13T20 8',
  '107':
    'M4 4Q12 1 20 4L19 15Q17 19 12 22Q7 19 5 15ZM8 10L10 6H15L17 10L14 17L11 14L13 10Z',
  logo: 'M2 11L12 5l10 6M2 19l10-6 10 6',
}
export const Icon = React.memo(function Icon({
  name,
  color = 'white',
  size = 22,
}: {
  name: keyof typeof paths
  color?: string
  size?: number
}) {
  return (
    <Svg width={size} height={size} viewBox="0 0 24 24">
      <Path
        d={paths[name]}
        stroke={color}
        fill="none"
        strokeWidth={name === 'logo' ? 3 : 1.75}
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </Svg>
  )
})
