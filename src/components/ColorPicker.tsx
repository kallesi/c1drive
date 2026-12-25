import React, { useState } from 'react'
import {
  Modal,
  View,
  Text,
  Pressable,
  GestureResponderEvent,
} from 'react-native'
import { useSettings, save } from '../store'
import { channels, legible, rgbHex } from '../utils/car'
import { ui, Button, useScale, muted } from './ui'
import { Lite } from '../three/Lite'

function Channel({
  value,
  name,
  onChange,
}: {
  value: number
  name: string
  onChange: (n: number) => void
}) {
  const s = useScale(),
    [width, setWidth] = useState(1)
  const change = (e: GestureResponderEvent) =>
    onChange(
      Math.round(
        Math.min(1, Math.max(0, e.nativeEvent.locationX / width)) * 255,
      ),
    )
  return (
    <View style={[ui.row, { gap: 12 * s }]}>
      <Text style={{ color: 'white', fontSize: 16 * s, width: 50 * s }}>
        {name}
      </Text>
      <View
        onLayout={(e) => setWidth(e.nativeEvent.layout.width)}
        style={[ui.fill, { height: 46 * s, justifyContent: 'center' }]}
        onStartShouldSetResponder={() => true}
        onResponderGrant={change}
        onResponderMove={change}
      >
        <View
          pointerEvents="none"
          style={{ height: 9 * s, borderRadius: 8, backgroundColor: '#303e54' }}
        >
          <View
            style={{
              borderRadius: 8,
              height: '100%',
              backgroundColor:
                name === 'Red'
                  ? '#ff6464'
                  : name === 'Green'
                    ? '#42d795'
                    : '#519afb',
              width: (value / 255) * width,
            }}
          />
          <View
            style={{
              position: 'absolute',
              top: -7 * s,
              left: (value / 255) * width - 11 * s,
              width: 23 * s,
              height: 23 * s,
              borderRadius: 16,
              backgroundColor: 'white',
            }}
          />
        </View>
      </View>
      <Text
        style={[
          ui.number,
          { fontSize: 17 * s, width: 38 * s, textAlign: 'right' },
        ]}
      >
        {value}
      </Text>
    </View>
  )
}
export function ColorPicker({ field }: { field: 'paint' | 'accent' }) {
  const s = useScale(),
    saved = useSettings((x) => x[field]),
    accent = useSettings((x) => x.accent)
  const [open, show] = useState(false),
    [values, set] = useState(channels(saved))
  const hex = rgbHex(values),
    valid = field === 'paint' || legible(hex)
  return (
    <>
      <Pressable
        accessibilityLabel={'Custom ' + field}
        style={[
          ui.center,
          {
            width: 46 * s,
            height: 36 * s,
            borderRadius: 15 * s,
            backgroundColor: '#2b3950',
          },
        ]}
        onPress={() => {
          set(channels(saved))
          show(true)
        }}
      >
        <View
          style={[
            ui.center,
            {
              backgroundColor: saved,
              width: 26 * s,
              height: 26 * s,
              borderRadius: 20,
            },
          ]}
        >
          <Text
            style={{
              fontSize: 18 * s,
              color: legible(saved) ? '#111' : 'white',
            }}
          >
            +
          </Text>
        </View>
      </Pressable>
      <Modal
        visible={open}
        transparent
        animationType="fade"
        onRequestClose={() => show(false)}
        statusBarTranslucent
      >
        <View style={[ui.fill, ui.center, { backgroundColor: '#030914d9' }]}>
          <View
            style={[
              ui.panel,
              {
                backgroundColor: '#111e32',
                width: '90%',
                padding: 24 * s,
                gap: 16 * s,
              },
            ]}
          >
            <View style={ui.between}>
              <Text style={[ui.title, { fontSize: 22 * s }]}>
                {field === 'paint' ? 'Body paint' : 'Dashboard accent'}
              </Text>
              <View style={[ui.row, { gap: 12 * s }]}>
                <View
                  style={{
                    width: 48 * s,
                    height: 24 * s,
                    borderRadius: 10,
                    backgroundColor: hex,
                  }}
                />
                <Text style={[ui.number, { fontSize: 20 * s }]}>{hex}</Text>
              </View>
            </View>
            <View style={[ui.row, { gap: 35 * s }]}>
              <View style={{ flex: 1, height: 210 * s }}>
                <Lite
                  color={field === 'accent' ? hex : accent}
                  preview={field === 'paint' ? hex : undefined}
                />
              </View>
              <View style={ui.fill}>
                {['Red', 'Green', 'Blue'].map((name, i) => (
                  <Channel
                    key={name}
                    name={name}
                    value={values[i]}
                    onChange={(v) =>
                      set((old) => old.map((n, j) => (j === i ? v : n)))
                    }
                  />
                ))}
                <Text
                  style={{ color: valid ? muted : '#ffb34e', fontSize: 14 * s }}
                >
                  {valid
                    ? 'Tap or drag to mix a color'
                    : 'Choose a brighter accent for readable text'}
                </Text>
              </View>
            </View>
            <View style={[ui.row, { justifyContent: 'flex-end', gap: 12 * s }]}>
              <Button label="Cancel" onPress={() => show(false)} />
              <Button
                label="Apply"
                active
                disabled={!valid}
                onPress={() => {
                  save({ [field]: hex })
                  show(false)
                }}
              />
            </View>
          </View>
        </View>
      </Modal>
    </>
  )
}
