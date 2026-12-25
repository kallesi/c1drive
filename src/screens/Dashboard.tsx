import { Clock, Shortcuts } from '../components/Launcher'
import React from 'react'
import { View, Text } from 'react-native'
import { ui, Button, useScale, cyan, red, amber, green } from '../components/ui'
import { RpmArc } from '../components/RpmArc'
import { Telemetry } from '../components/Telemetry'
import { useLive, useSettings, save } from '../store'
import { Scene } from '../three/Scene'
import { Lite } from '../three/Lite'
export function Dashboard({ connect }: { connect?: () => void } = {}) {
  const s = useScale(),
    lite = useSettings((x) => x.lite)
  const hot = useLive((x) => (x.data.coolant || 0) > 100),
    codes = useLive((x) => x.codes),
    online = useLive((x) => x.online)
  const accent = useSettings((x) => x.accent)
  const color = hot ? red : codes?.length ? amber : accent
  return (
    <View style={[ui.fill, { flexDirection: 'row', gap: 12 * s }]}>
      {!online ? (
        <Clock large connect={connect} />
      ) : (
        <View style={[ui.panel, { flex: 32 }]}>
          <RpmArc />
        </View>
      )}
      <View style={[{ flex: online ? 41 : 52 }]}>
        <View
          style={[
            ui.between,
            { paddingHorizontal: 15 * s, paddingTop: 12 * s },
          ]}
        >
          <View
            style={[
              ui.row,
              {
                gap: 7 * s,
                opacity: online ? 1 : 0,
                backgroundColor: '#0a172bbb',
                padding: 8 * s,
                borderRadius: 18,
              },
            ]}
          >
            <View
              style={{
                width: 7 * s,
                height: 7 * s,
                borderRadius: 6,
                backgroundColor: color === accent && online ? green : color,
              }}
            />
            <Text
              style={{
                fontWeight: '600',
                color: color === accent ? '#dde2ea' : color,
                fontSize: 14 * s,
              }}
            >
              {hot
                ? 'High coolant temperature'
                : codes?.length
                  ? 'Fault detected'
                  : !online
                    ? 'C1  ·  5-door'
                    : codes
                      ? 'No stored faults'
                      : 'Monitoring'}
            </Text>
          </View>
          <Button
            label={lite ? 'View 3D' : '2D Lite'}
            onPress={() => save({ lite: !lite })}
          />
        </View>
        {lite ? <Lite color={color} /> : <Scene color={color} />}
      </View>
      {online ? <Telemetry /> : <Shortcuts />}
    </View>
  )
}
