import React, { useEffect, useState } from 'react'
import {
  View,
  Text,
  Pressable,
  Image,
  FlatList,
  TextInput,
  Modal,
  Alert,
  NativeModules,
  AppState,
  DeviceEventEmitter,
} from 'react-native'
import { create } from 'zustand'
import { AppInfo, primaryShortcut, timeParts, defaultApp } from '../utils/apps'
import { useSettings, save, useLive } from '../store'
import { ui, Icon, muted, Button, useScale, bg, card } from './ui'
import { obd } from '../services/obd2/OBD2Service'
import { gaugeText } from '../utils/gauge'
const drive = NativeModules.Drive
const useApps = create(() => ({
  apps: [] as AppInfo[],
  pick: -2,
  loading: false,
}))
const close = () => useApps.setState({ pick: -2 })
async function refresh() {
  if (useApps.getState().loading) return
  useApps.setState({ loading: true })
  try {
    const apps: AppInfo[] = await drive.listApps()
    useApps.setState({
      apps: apps.sort((a, b) => a.name.localeCompare(b.name)),
    })
  } catch {
    Alert.alert('Apps', 'Cannot read the installed app list.')
  } finally {
    useApps.setState({ loading: false })
  }
}
function menu(pick = -1) {
  useApps.setState({ pick })
  void refresh()
}
export async function launch(id: string) {
  try {
    const { overlay, accent, hours12, shortcuts } = useSettings.getState()
    const primary = primaryShortcut(shortcuts[0], useApps.getState().apps).app
    await drive.launch(id, overlay && primary?.id === id, accent, hours12)
    close()
  } catch {
    Alert.alert(
      'Unable to launch',
      'Check the app is enabled or choose another shortcut.',
    )
  }
}
function assign(index: number, id: string) {
  const shortcuts = [...useSettings.getState().shortcuts]
  shortcuts[index] = id
  save({ shortcuts })
  close()
}
function slot(index: number, apps: AppInfo[], keys: string[]) {
  const id = keys[index]
  if (!index) return primaryShortcut(id, apps).app
  return (
    defaultApp(id, apps) ??
    apps.find((x) => x.id === id) ??
    (id === 'settings' ? { id, name: 'System' } : undefined)
  )
}
function Badge({ app, size }: { app?: AppInfo; size: number }) {
  const accent = useSettings((x) => x.accent)
  if (app?.icon)
    return (
      <Image style={{ width: size, height: size }} source={{ uri: app.icon }} />
    )
  if (app?.id === 'settings')
    return <Icon name="Settings" size={size * 0.88} color={accent} />
  return (
    <Text
      style={{
        color: app ? accent : muted,
        fontSize: size * 0.78,
        lineHeight: size,
      }}
    >
      {app?.name[0] ?? '+'}
    </Text>
  )
}
export function Shortcuts() {
  const s = useScale(),
    apps = useApps((x) => x.apps),
    keys = useSettings((x) => x.shortcuts)
  return (
    <View
      style={[
        ui.panel,
        {
          flex: 25,
          marginVertical: 42 * s,
          padding: 12 * s,
          gap: 9 * s,
          backgroundColor: '#09182c9a',
          borderWidth: 1,
          borderColor: '#daecff29',
          borderRadius: 26 * s,
        },
      ]}
    >
      <View style={ui.between}>
        <Text style={{ color: 'white', fontSize: 17 * s, fontWeight: '600' }}>
          Shortcuts
        </Text>
        <Button label="Edit" onPress={() => menu(-3)} />
      </View>
      {[
        [1, 2],
        [3, 4],
      ].map((row) => (
        <View
          key={row[0]}
          style={{ flex: 1, flexDirection: 'row', gap: 10 * s }}
        >
          {row.map((i) => {
            const app = slot(i, apps, keys)
            return (
              <Pressable
                key={i}
                style={({ pressed }) => [
                  ui.center,
                  ui.fill,
                  {
                    borderRadius: 15 * s,
                    backgroundColor: pressed ? '#304351' : '#b3d4ff19',
                    gap: 9 * s,
                    padding: 4,
                  },
                ]}
                onLongPress={() => menu(i)}
                onPress={() => (app ? launch(app.id) : menu(i))}
              >
                <Badge app={app} size={43 * s} />
                <Text
                  numberOfLines={1}
                  style={{ color: app ? 'white' : muted, fontSize: 14 * s }}
                >
                  {app?.name ?? 'Add app'}
                </Text>
              </Pressable>
            )
          })}
        </View>
      ))}
    </View>
  )
}
export function Clock({
  large = false,
  connect,
}: {
  large?: boolean
  connect?: () => void
}) {
  const [now, set] = useState(new Date()),
    s = useScale(),
    { accent, hours12 } = useSettings()
  const status = useLive((x) => x.status)
  useEffect(() => {
    const t = setInterval(() => set(new Date()), 5000)
    return () => clearInterval(t)
  }, [])
  const { time, day, date, period } = timeParts(now, hours12)
  if (!large)
    return (
      <View style={[ui.row, { gap: 14 * s }]}>
        <Text style={{ color: muted, fontSize: 14 * s }}>
          {day.slice(0, 3)} · {date}
        </Text>
        <Text style={[ui.number, { fontSize: 22 * s }]}>
          {time} {period}
        </Text>
      </View>
    )
  return (
    <View style={[ui.center, { flex: 25, gap: 7 * s }]}>
      <Text
        style={{
          color: accent,
          fontSize: 16 * s,
          letterSpacing: 3 * s,
          fontWeight: '600',
        }}
      >
        {day.toUpperCase()}
      </Text>
      <Text
        style={[
          ui.number,
          {
            fontSize: (period ? 64 : 79) * s,
            fontFamily: 'sans-serif-light',
            fontWeight: '300',
            letterSpacing: -3 * s,
            includeFontPadding: false,
          },
        ]}
      >
        {time}
        <Text style={{ fontSize: 16 * s, letterSpacing: 0 }}>
          {period ? ' ' + period : ''}
        </Text>
      </Text>
      <Text style={{ color: '#d2d6e0', fontSize: 19 * s }}>{date}</Text>
      <View
        style={{
          width: 42 * s,
          height: 2,
          backgroundColor: accent,
          borderRadius: 2,
          marginVertical: 14 * s,
        }}
      />
      <Text
        numberOfLines={1}
        style={{ color: '#c4d6eb', fontSize: 14 * s, maxWidth: '90%' }}
      >
        {status === 'Offline' ? 'OBD2 disconnected' : status}
      </Text>
      <Button label="Connect adapter" active onPress={() => connect?.()} />
    </View>
  )
}
export function Dock({ home }: { home: () => void }) {
  const s = useScale(),
    { pick, apps, loading } = useApps(),
    { shortcuts, accent } = useSettings()
  const { app: cp, label } = primaryShortcut(shortcuts[0], apps),
    [query, search] = useState('')
  useEffect(() => search(''), [pick])
  useEffect(() => {
    void refresh()
    const pulse = DeviceEventEmitter.addListener('overlayPulse', () => {
      const { mph, hours12, mode } = useSettings.getState()
      const sim = mode === 'Simulator'
      const live = useLive.getState()
      const readings = live.online ? obd.floatingData() : undefined
      if (live.online && !readings) return
      drive.updateGauge(...gaugeText(new Date(), readings, mph, hours12, sim))
    })
    const probe = setInterval(() => {
      if (AppState.currentState === 'active') void obd.attached()
    }, 4000)
    const h = DeviceEventEmitter.addListener('driveHome', () => {
      close()
      home()
    })
    const u = DeviceEventEmitter.addListener(
      'usbChanged',
      () => void obd.attached(),
    )
    const a = AppState.addEventListener('change', (state) => {
      if (state === 'active') {
        void refresh()
        void obd.attached()
      }
    })
    return () => {
      pulse.remove()
      clearInterval(probe)
      a.remove()
      u.remove()
      h.remove()
    }
  }, [])
  const filtered = apps.filter((x) =>
    (x.name + ' ' + x.id).toLowerCase().includes(query.trim().toLowerCase()),
  )
  return (
    <View style={[ui.row, { gap: 9 * s }]}>
      <Pressable
        accessibilityRole="button"
        accessibilityLabel={label}
        accessibilityHint="Hold to choose another app"
        onLongPress={() => menu(0)}
        onPress={() => (cp ? launch(cp.id) : menu(0))}
        style={[
          ui.row,
          ui.center,
          {
            backgroundColor: accent + '22',
            borderRadius: 22 * s,
            height: Math.max(34, 41 * s),
            paddingHorizontal: 15 * s,
            gap: 9 * s,
          },
        ]}
      >
        {cp ? (
          <Badge app={cp} size={25 * s} />
        ) : (
          <Icon
            name={shortcuts[0] ? 'Grid' : 'Phone'}
            color={accent}
            size={22 * s}
          />
        )}
        <Text
          numberOfLines={1}
          style={{
            maxWidth: 145 * s,
            fontSize: 16 * s,
            color: accent,
            fontWeight: '700',
          }}
        >
          {label}
        </Text>
      </Pressable>
      <Pressable
        onPress={() => menu()}
        style={[
          ui.row,
          ui.center,
          {
            backgroundColor: '#ffffff1c',
            borderRadius: 22 * s,
            height: Math.max(34, 41 * s),
            paddingHorizontal: 15 * s,
            gap: 9 * s,
          },
        ]}
      >
        <Icon name="Grid" size={20 * s} />
        <Text style={{ color: 'white', fontSize: 16 * s, fontWeight: '600' }}>
          Apps
        </Text>
      </Pressable>
      <Modal
        visible={pick !== -2}
        onRequestClose={close}
        animationType="fade"
        statusBarTranslucent
      >
        <View
          style={[
            ui.fill,
            { backgroundColor: bg, padding: 22 * s, gap: 15 * s },
          ]}
        >
          <View style={ui.between}>
            <Text style={[ui.title, { fontSize: 22 * s }]}>
              {pick === -3
                ? 'Edit shortcuts'
                : pick === -1
                  ? 'All apps'
                  : pick === 0
                    ? 'Choose primary app'
                    : 'Choose shortcut ' + pick}
            </Text>
            <View style={[ui.row, { gap: 8 * s }]}>
              {pick === -1 && (
                <Button label="Edit shortcuts" onPress={() => menu(-3)} />
              )}
              {pick >= 0 && (
                <Button
                  label={pick === 0 ? 'Restore CPLink' : 'Remove'}
                  onPress={() => assign(pick, '')}
                />
              )}
              <Button label="Done" active onPress={close} />
            </View>
          </View>
          {pick === -3 ? (
            <View style={[ui.fill, { gap: 9 * s }]}>
              {shortcuts.map((key, i) => (
                <Pressable
                  key={i}
                  onPress={() => menu(i)}
                  style={[
                    ui.between,
                    {
                      flex: 1,
                      backgroundColor: card,
                      borderRadius: 13,
                      paddingHorizontal: 20 * s,
                    },
                  ]}
                >
                  <Text style={{ color: muted, fontSize: 16 * s }}>
                    {i ? 'Shortcut ' + i : 'Primary app'}
                  </Text>
                  <Text style={{ color: accent, fontSize: 17 * s }}>
                    {slot(i, apps, shortcuts)?.name ?? (i ? 'Add app' : label)}{' '}
                    ›
                  </Text>
                </Pressable>
              ))}
            </View>
          ) : (
            <>
              {pick === 0 && !cp && (
                <Text style={ui.label}>
                  {shortcuts[0]
                    ? 'The previous app is unavailable. Choose a replacement.'
                    : 'Choose any installed app for the top bar. CPLink is the default.'}
                </Text>
              )}
              <TextInput
                value={query}
                onChangeText={search}
                placeholder="Search installed apps"
                placeholderTextColor={muted}
                style={{
                  color: 'white',
                  backgroundColor: '#b3d4ff19',
                  borderRadius: 12,
                  paddingHorizontal: 16,
                  height: Math.max(40, 47 * s),
                  fontSize: 16 * s,
                }}
              />
              <FlatList
                keyboardShouldPersistTaps="handled"
                numColumns={5}
                data={filtered}
                keyExtractor={(x) => x.id}
                ListEmptyComponent={
                  <Text style={ui.label}>
                    {loading ? 'Loading apps…' : 'No matching apps'}
                  </Text>
                }
                renderItem={({ item }) => (
                  <Pressable
                    onPress={() =>
                      pick === -1 ? launch(item.id) : assign(pick, item.id)
                    }
                    style={({ pressed }) => [
                      ui.center,
                      {
                        width: '20%',
                        height: 112 * s,
                        gap: 9 * s,
                        backgroundColor: pressed ? card : bg,
                        borderRadius: 12,
                      },
                    ]}
                  >
                    <Badge app={item} size={53 * s} />
                    <Text
                      numberOfLines={1}
                      style={{
                        color: 'white',
                        fontSize: 15 * s,
                        maxWidth: '92%',
                      }}
                    >
                      {item.name}
                    </Text>
                  </Pressable>
                )}
              />
            </>
          )}
        </View>
      </Modal>
    </View>
  )
}
