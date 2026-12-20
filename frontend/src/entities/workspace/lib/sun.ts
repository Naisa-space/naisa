/**
 * 태양 위치 계산. NOAA 태양 계산식(Jean Meeus, Astronomical Algorithms의 저정밀 식)과 대기 굴절 보정을 쓴다.
 * 라이브러리(suncalc)와 비교한 결과는 docs/troubleshooting/110-sunlight.md에 있다.
 */
const RAD = Math.PI / 180

export interface SunPosition {
  /** 북쪽에서 시계 방향 각도(°). 90이면 동쪽 */
  azimuth: number
  /** 지평선에서 올려본 각도(°). 0보다 작으면 해가 진 것이다. */
  altitude: number
}

export interface Region {
  id: string
  name: string
  latitude: number
  longitude: number
}

/** 주소의 시·도로 고르는 지역. 시청 좌표를 쓴다. */
export const REGIONS: readonly Region[] = [
  { id: 'seoul', name: '서울', latitude: 37.5665, longitude: 126.978 },
  { id: 'incheon', name: '인천', latitude: 37.4563, longitude: 126.7052 },
  { id: 'gangneung', name: '강원', latitude: 37.8813, longitude: 127.7298 },
  { id: 'daejeon', name: '대전', latitude: 36.3504, longitude: 127.3845 },
  { id: 'sejong', name: '세종', latitude: 36.48, longitude: 127.289 },
  { id: 'cheongju', name: '충북', latitude: 36.6424, longitude: 127.489 },
  { id: 'hongseong', name: '충남', latitude: 36.6588, longitude: 126.6728 },
  { id: 'gwangju', name: '광주', latitude: 35.1595, longitude: 126.8526 },
  { id: 'jeonju', name: '전북', latitude: 35.8242, longitude: 127.148 },
  { id: 'muan', name: '전남', latitude: 34.8161, longitude: 126.4629 },
  { id: 'daegu', name: '대구', latitude: 35.8714, longitude: 128.6014 },
  { id: 'andong', name: '경북', latitude: 36.5684, longitude: 128.7294 },
  { id: 'busan', name: '부산', latitude: 35.1796, longitude: 129.0756 },
  { id: 'ulsan', name: '울산', latitude: 35.5384, longitude: 129.3114 },
  { id: 'changwon', name: '경남', latitude: 35.2279, longitude: 128.6811 },
  { id: 'jeju', name: '제주', latitude: 33.4996, longitude: 126.5312 },
]

/** 주소 앞부분으로 지역을 고른다. 모르면 서울 */
export function regionOf(address: string | null | undefined): Region {
  const text = address?.trim() ?? ''
  const aliases: [string, string][] = [
    ['경기', 'seoul'],
    ['강원', 'gangneung'],
    ['충청북', 'cheongju'],
    ['충북', 'cheongju'],
    ['충청남', 'hongseong'],
    ['충남', 'hongseong'],
    ['전라북', 'jeonju'],
    ['전북', 'jeonju'],
    ['전라남', 'muan'],
    ['전남', 'muan'],
    ['경상북', 'andong'],
    ['경북', 'andong'],
    ['경상남', 'changwon'],
    ['경남', 'changwon'],
  ]
  const byName = REGIONS.find((region) => text.startsWith(region.name))
  const byAlias = aliases.find(([prefix]) => text.startsWith(prefix))?.[1]
  return byName ?? REGIONS.find(({ id }) => id === byAlias) ?? REGIONS[0]!
}

/** 대기 굴절로 실제보다 높아 보이는 정도(°). NOAA 식 */
function refraction(altitude: number) {
  if (altitude > 85) return 0
  const tangent = Math.tan(altitude * RAD)
  const seconds =
    altitude > 5
      ? 58.1 / tangent - 0.07 / tangent ** 3 + 0.000086 / tangent ** 5
      : altitude > -0.575
        ? 1735 + altitude * (-518.2 + altitude * (103.4 + altitude * (-12.79 + altitude * 0.711)))
        : -20.772 / tangent
  return seconds / 3600
}

export function sunPosition(date: Date, latitude: number, longitude: number): SunPosition {
  const { azimuth, geometric } = solar(date, latitude, longitude)
  return { azimuth, altitude: geometric + refraction(geometric) }
}

/** 굴절 보정 전 고도(geometric)와 방위 */
function solar(date: Date, latitude: number, longitude: number) {
  const julianDay = date.getTime() / 86_400_000 + 2_440_587.5
  const t = (julianDay - 2_451_545) / 36_525
  const meanLongitude = (280.46646 + t * (36_000.76983 + 0.0003032 * t)) % 360
  const anomaly = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
  const eccentricity = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
  const center =
    Math.sin(anomaly * RAD) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
    Math.sin(2 * anomaly * RAD) * (0.019993 - 0.000101 * t) +
    Math.sin(3 * anomaly * RAD) * 0.000289
  const omega = 125.04 - 1934.136 * t
  const apparentLongitude = meanLongitude + center - 0.00569 - 0.00478 * Math.sin(omega * RAD)
  const meanObliquity = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
  const obliquity = meanObliquity + 0.00256 * Math.cos(omega * RAD)
  const declination = Math.asin(Math.sin(obliquity * RAD) * Math.sin(apparentLongitude * RAD))

  const y = Math.tan((obliquity / 2) * RAD) ** 2
  const l0 = meanLongitude * RAD
  const m = anomaly * RAD
  const equationOfTime =
    (4 / RAD) *
    (y * Math.sin(2 * l0) -
      2 * eccentricity * Math.sin(m) +
      4 * eccentricity * y * Math.sin(m) * Math.cos(2 * l0) -
      0.5 * y * y * Math.sin(4 * l0) -
      1.25 * eccentricity * eccentricity * Math.sin(2 * m))
  const minutes = date.getUTCHours() * 60 + date.getUTCMinutes() + date.getUTCSeconds() / 60
  const solarMinutes = (((minutes + equationOfTime + 4 * longitude) % 1440) + 1440) % 1440
  const hourAngle = (solarMinutes / 4 - 180) * RAD

  const lat = latitude * RAD
  const cosZenith =
    Math.sin(lat) * Math.sin(declination) +
    Math.cos(lat) * Math.cos(declination) * Math.cos(hourAngle)
  const geometric = 90 - Math.acos(Math.min(1, Math.max(-1, cosZenith))) / RAD
  const azimuth =
    (Math.atan2(
      Math.sin(hourAngle),
      Math.cos(hourAngle) * Math.sin(lat) - Math.tan(declination) * Math.cos(lat),
    ) /
      RAD +
      540) %
    360
  return { azimuth, geometric }
}

/** 한국 표준시(UTC+9) 날짜·분으로 Date를 만든다. */
export function koreaTime(day: string, minutes: number): Date {
  const [year, month, date] = day.split('-').map(Number) as [number, number, number]
  return new Date(Date.UTC(year, month - 1, date, 0, minutes - 9 * 60))
}

/**
 * 그날 해 뜨고 지는 시각(한국 표준시, 0시부터 분). 굴절 보정 전 고도 -0.833°(굴절 34′ + 해 반지름 16′)를 기준으로 한다.
 * 굴절을 이미 더한 고도와 비교하면 굴절을 두 번 빼서 2분쯤 어긋난다.
 * 2분 간격으로 찾은 뒤 그 안에서 나눠 1분 단위로 맞춘다.
 */
export function sunTimes(
  day: string,
  latitude: number,
  longitude: number,
): { sunrise: number; sunset: number } | undefined {
  const HORIZON = -0.833
  const above = (minute: number) =>
    solar(koreaTime(day, minute), latitude, longitude).geometric > HORIZON
  const refine = (from: number, to: number) => {
    let low = from
    let high = to
    while (high - low > 0.5) {
      const middle = (low + high) / 2
      if (above(middle) === above(low)) low = middle
      else high = middle
    }
    return Math.round(high)
  }
  let sunrise: number | undefined
  let sunset: number | undefined
  for (let minute = 0; minute < 1440; minute += 2) {
    const now = above(minute)
    const next = above(minute + 2)
    if (!now && next && sunrise === undefined) sunrise = refine(minute, minute + 2)
    if (now && !next) sunset = refine(minute, minute + 2)
  }
  return sunrise !== undefined && sunset !== undefined ? { sunrise, sunset } : undefined
}

/**
 * 도면 좌표에서 해가 있는 쪽 방향(위에서 본 시계 방향, 도면 위쪽이 0°).
 * north는 도면 위쪽에서 시계 방향으로 잰 실제 북쪽 각도다.
 */
export const planAzimuth = (azimuth: number, north: number) => (((azimuth + north) % 360) + 360) % 360
