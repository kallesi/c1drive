export type AppInfo = { id: string; name: string; icon?: string }
export function findCPLink(apps: AppInfo[]) {
  const normalized = (s: string) => s.toLowerCase().replace(/[^a-z0-9]/g, '')
  return (
    apps.find((a) => normalized(a.name) === 'cplink') ??
    apps.find(
      (a) =>
        normalized(a.name).startsWith('cplink') ||
        normalized(a.id.split('/')[0]).endsWith('cplink'),
    )
  )
}
export function timeParts(now: Date, hours12: boolean) {
  const hour = now.getHours()
  return {
    time:
      String(hours12 ? hour % 12 || 12 : hour).padStart(2, '0') +
      ':' +
      String(now.getMinutes()).padStart(2, '0'),
    period: hours12 ? (hour >= 12 ? 'PM' : 'AM') : '',
    day: [
      'Sunday',
      'Monday',
      'Tuesday',
      'Wednesday',
      'Thursday',
      'Friday',
      'Saturday',
    ][now.getDay()],
    date:
      now.getDate() +
      ' ' +
      [
        'January',
        'February',
        'March',
        'April',
        'May',
        'June',
        'July',
        'August',
        'September',
        'October',
        'November',
        'December',
      ][now.getMonth()] +
      ' ' +
      now.getFullYear(),
  }
}
export function defaultApp(key: string, apps: AppInfo[]) {
  const patterns: Record<string, RegExp> = {
    clock: /^(desk)?clock(google)?$/,
    files: /^(files|documentsui|filemanager)$/,
    calculator: /^calculator2?$/,
  }
  return apps.find((a) =>
    patterns[key]?.test(a.id.split('/')[0].split('.').pop()!.toLowerCase()),
  )
}

// An explicit choice wins even if CPLink is installed later. An uninstalled
// target should open the picker rather than silently launching something else.
export function primaryShortcut(id: string, apps: AppInfo[]) {
  const app = id ? apps.find((a) => a.id === id) : findCPLink(apps)
  return { app, label: id ? (app?.name ?? 'Choose app') : 'CPLink' }
}
