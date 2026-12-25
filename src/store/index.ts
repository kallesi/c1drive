import { create } from 'zustand'
import AsyncStorage from '@react-native-async-storage/async-storage'
import { Data } from '../utils/pids'
export type Mode = 'Simulator' | 'Classic' | 'BLE'
const defaults = {
  mode: 'Simulator' as Mode,
  address: '',
  auto: false,
  lite: false,
  mph: false,
  eco: true,
  scale: 1,
}
type Settings = typeof defaults
export const useSettings = create(() => defaults)
export function save(p: Partial<Settings>) {
  useSettings.setState(p)
  AsyncStorage.setItem(
    'c1-drive',
    JSON.stringify(useSettings.getState()),
  ).catch(() => useLive.setState({ status: 'Unable to save settings' }))
}
export async function restore() {
  const raw = await AsyncStorage.getItem('c1-drive')
  if (raw) useSettings.setState(JSON.parse(raw))
}
type Live = {
  data: Data
  history: Data[]
  status: string
  online: boolean
  codes: string[] | null
  hot: boolean
}
export const initial: Live = {
  data: {},
  history: [],
  status: 'Offline',
  online: false,
  codes: null,
  hot: false,
}
export const useLive = create(() => initial)
let last = 0
export function publish(data: Data) {
  const now = Date.now()
  if (now - last >= 500) {
    last = now
    useLive.setState((s) => ({
      data,
      history: [...s.history.slice(-119), data],
    }))
  } else useLive.setState({ data })
}
