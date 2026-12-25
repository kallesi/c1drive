import React from 'react'
import { View, Text, Pressable } from 'react-native'
import { useLive, useSettings } from '../store'
import { Icon, ui, muted, cyan, green, amber, useScale } from './ui'
export const tabs = [
  'Dashboard',
  'Live Graphs',
  'Fault Codes (DTC)',
  'Settings',
] as const
export function BottomNav({
  tab,
  set,
}: {
  tab: number
  set: (i: number) => void
}) {
  const s = useScale(),
    cyan = useSettings((x) => x.accent),
    online = useLive((x) => x.online),
    mode = useSettings((x) => x.mode),
    fault = useLive((x) => !!x.codes?.length)
  return (
    <View
      style={[
        ui.row,
        {
          height: Math.max(46, s * 67),
          borderTopColor: '#25262e',
          borderTopWidth: 1,
          paddingHorizontal: 10 * s,
          backgroundColor: '#101014',
        },
      ]}
    >
      {tabs.map((name, i) => {
        const color = tab === i ? cyan : muted
        return (
          <Pressable
            key={name}
            onPress={() => set(i)}
            style={[
              ui.row,
              ui.center,
              { flex: i === 2 ? 1.32 : 1, height: '100%', gap: 8 * s },
            ]}
          >
            {tab === i && (
              <View
                style={{
                  position: 'absolute',
                  top: 0,
                  height: 3,
                  width: '62%',
                  backgroundColor: cyan,
                  borderRadius: 3,
                }}
              />
            )}
            <Icon
              name={name}
              size={22 * s}
              color={i === 2 && fault ? amber : color}
            />
            <Text
              style={{
                fontWeight: '600',
                color,
                fontSize: Math.max(11, 15 * s),
              }}
            >
              {name}
            </Text>
          </Pressable>
        )
      })}
      <Pressable
        onPress={() => set(3)}
        style={[
          ui.row,
          ui.center,
          {
            flex: 1,
            gap: 9 * s,
            borderLeftWidth: 1,
            borderLeftColor: '#30313a',
          },
        ]}
      >
        <View
          style={{
            width: 9 * s,
            height: 9 * s,
            borderRadius: 10,
            backgroundColor: online
              ? mode === 'Simulator'
                ? cyan
                : green
              : muted,
          }}
        />
        <Text style={{ color: '#dcdee6', fontSize: Math.max(11, 14 * s) }}>
          {online
            ? mode === 'Simulator'
              ? mode
              : 'OBD2 · ' + mode
            : 'No adapter'}
        </Text>
      </Pressable>
    </View>
  )
}
