import { Command, Data, pids } from '../../utils/pids'

// Accept headerless ELM replies, numbered lines and ISO-TP CAN frames.
function frames(raw: string) {
  const packets: string[] = []
  let remaining = 0,
    next = 1
  for (let line of raw
    .toUpperCase()
    .replace(/SEARCHING\.*|BUS INIT[^\r\n]*/g, '')
    .split(/[\r\n>]+/)) {
    line = line.replace(/\s/g, '')
    const index = line.match(/^([0-9A-F]):/)
    if (index) line = line.slice(2)
    if (!/^[A-F0-9]+$/.test(line)) continue
    if (index && index[1] !== '0' && packets.length) {
      packets[packets.length - 1] += line
      continue
    }
    if (/^(7E[89A-F]|18DAF1..)/.test(line)) {
      line = line.replace(/^(7E[89A-F]|18DAF1..)/, '')
      const pci = parseInt(line.slice(0, 2), 16)
      if (pci < 16) line = line.slice(2, 2 + pci * 2)
      else if (pci < 32) {
        remaining = parseInt(line.slice(1, 4), 16) * 2
        next = 1
        line = line.slice(4)
        remaining -= line.length
      } else if (pci < 48 && remaining > 0) {
        if (pci !== 32 + next) {
          packets.pop()
          remaining = 0
          continue
        }
        packets[packets.length - 1] += line.slice(2, 2 + remaining)
        remaining -= line.length - 2
        next = (next + 1) % 16
        continue
      }
    }
    if (line.length % 2 === 0) packets.push(line)
  }
  if (remaining > 0) packets.pop()
  return packets
}
export function decode(cmd: Command, raw: string): Data | null {
  if (cmd === 'ATRV') {
    const match = raw
      .toUpperCase()
      .replace(/ATRV/g, '')
      .trim()
      .match(/^(\d{1,2}(?:\.\d+)?)\s*V\s*>?$/)
    return match ? { volts: Number(match[1]) } : null
  }
  const reply = frames(raw).find((x) => x.startsWith('41' + cmd.slice(2)))
  if (!reply || reply.length < (cmd === '010C' ? 8 : 6)) return null
  const [key, formula] = pids[cmd]
  return {
    [key]: formula(
      parseInt(reply.slice(4, 6), 16),
      parseInt(reply.slice(6, 8), 16),
    ),
  }
}
export function dtcs(raw: string) {
  const codes = new Set<string>()
  let valid = false
  for (const packet of frames(raw)) {
    if (!packet.startsWith('43')) continue
    let body = packet.slice(2)
    if (!body) continue
    if (body.length % 4 === 2) {
      const count = parseInt(body.slice(0, 2), 16)
      if (body.length < 2 + count * 4) continue
      body = body.slice(2, 2 + count * 4)
    }
    valid = true
    for (const word of body.match(/.{4}/g) || []) {
      if (word === '0000') continue
      const first = parseInt(word[0], 16)
      codes.add('PCBU'[first >> 2] + (first & 3) + word.slice(1))
    }
  }
  if (!valid) throw Error('No valid Mode 03 response')
  return [...codes]
}
