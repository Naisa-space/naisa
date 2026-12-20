import { describe, expect, it } from 'vitest'

import { koreaTime, planAzimuth, REGIONS, regionOf, sunPosition, sunTimes } from './sun'

/**
 * 기준값은 고정밀 천문 라이브러리 astronomy-engine 2.1.19(대기 굴절 normal)로 구했다.
 * 서울 하지 일출 05:11·일몰 19:57은 한국천문연구원이 공개하는 값과 같다.
 */
const POSITIONS = [
  ['seoul', '2026-03-20', '09:00', 113.38, 26.97],
  ['seoul', '2026-06-21', '12:00', 150.46, 74.13],
  ['seoul', '2026-09-23', '15:00', 232.81, 38.06],
  ['seoul', '2026-12-22', '13:00', 187.71, 28.63],
  ['seoul', '2026-12-22', '16:30', 233.08, 7.17],
  ['busan', '2026-03-20', '09:00', 113.81, 29.47],
  ['busan', '2026-06-21', '12:00', 153.1, 77.03],
  ['busan', '2026-09-23', '15:00', 236.35, 38.06],
  ['busan', '2026-12-22', '13:00', 190.12, 30.72],
  ['busan', '2026-12-22', '16:30', 234.69, 7.21],
] as const
const TIMES = [
  ['seoul', '2026-06-21', 311, 1197],
  ['seoul', '2026-12-22', 463, 1038],
  ['busan', '2026-06-21', 310, 1181],
  ['busan', '2026-12-22', 448, 1036],
] as const

const place = (id: string) => REGIONS.find((region) => region.id === id)!
const minutes = (time: string) => {
  const [hour, minute] = time.split(':').map(Number) as [number, number]
  return hour * 60 + minute
}

describe('태양 위치', () => {
  it.each(POSITIONS)('%s %s %s', (id, day, time, azimuth, altitude) => {
    const { latitude, longitude } = place(id)

    const sun = sunPosition(koreaTime(day, minutes(time)), latitude, longitude)

    expect(Math.abs(sun.azimuth - azimuth)).toBeLessThan(0.05)
    expect(Math.abs(sun.altitude - altitude)).toBeLessThan(0.05)
  })

  it.each(TIMES)('%s %s 일출·일몰은 1분 안으로 맞다', (id, day, sunrise, sunset) => {
    const { latitude, longitude } = place(id)

    const times = sunTimes(day, latitude, longitude)!

    expect(Math.abs(times.sunrise - sunrise)).toBeLessThanOrEqual(1)
    expect(Math.abs(times.sunset - sunset)).toBeLessThanOrEqual(1)
  })

  it('밤에는 고도가 0보다 낮다', () => {
    const { latitude, longitude } = place('seoul')
    expect(sunPosition(koreaTime('2026-12-22', 0), latitude, longitude).altitude).toBeLessThan(-30)
  })
})

describe('지역과 방향', () => {
  it('주소의 시·도로 지역을 고르고, 모르면 서울로 본다', () => {
    expect(regionOf('부산 해운대구').id).toBe('busan')
    expect(regionOf('경상남도 창원시').id).toBe('changwon')
    expect(regionOf('경기 성남시').id).toBe('seoul')
    expect(regionOf(null).id).toBe('seoul')
    expect(regionOf('어딘가').id).toBe('seoul')
  })

  it('도면 위쪽이 북쪽이 아니면 그만큼 돌려 본다', () => {
    // 남쪽(180°)에 있는 해는, 실제 북쪽이 도면 오른쪽(90°)이면 도면 왼쪽(270°)에 있다.
    expect(planAzimuth(180, 90)).toBe(270)
    expect(planAzimuth(350, 30)).toBe(20)
  })
})
