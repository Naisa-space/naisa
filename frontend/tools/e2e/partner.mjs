// 테스트 프로필 backend와 실제 FE를 연결해 13단계 이사업체 가입·권한 흐름을 검증한다.
// 로그인(테스트 로그인, 카카오와 같은 JWT·Refresh 계약) → 업체 신청 → 사업자 정보·증빙 → 제출 → 관리자 반려
// → 재신청 → 관리자 승인 → 권한 갱신 → 업체 전용 화면 → 프로필·영업 상태·지역·유형 수정 → 새로고침 유지
// 관리자 화면은 이번 단계 범위가 아니어서 승인·반려는 관리자 API를 직접 호출한다.
// 사용법: node tools/e2e/partner.mjs <화면 주소> <backend 주소> <신청 회원 ID> <관리자 회원 ID> [스크린샷 폴더] [사업자등록번호]
import { chromium } from 'playwright'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', applicantId = '1', adminId = '3', shots,
  businessNumber = '124-81-00998'] =
  process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const PDF = Buffer.from('%PDF-1.7\n사업자등록증\n%%EOF')

function expect(condition, message) {
  if (!condition) throw new Error(message)
}

async function login(userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const response = await context.request.get(`${backend}/test/login/${userId}`)
  if (!response.ok()) throw new Error(`테스트 로그인 실패: ${response.status()}`)
  return { context, accessToken: (await response.json()).accessToken }
}

/** 관리자 API 호출(Bearer + CSRF). 화면이 없어 직접 부른다. */
async function adminCall(admin, method, path, body) {
  const csrf = await (await admin.context.request.get(`${backend}/api/auth/csrf`)).json()
  const response = await admin.context.request.fetch(`${backend}${path}`, {
    method,
    headers: { Authorization: `Bearer ${admin.accessToken}`, 'X-XSRF-TOKEN': csrf.data.token },
    data: body,
  })
  const json = await response.json()
  if (!response.ok()) throw new Error(`${method} ${path} 실패: ${response.status()} ${JSON.stringify(json)}`)
  return json.data
}

const applicant = await login(applicantId)
const admin = await login(adminId)
const page = await applicant.context.newPage()
const button = (name) => page.getByRole('button', { name, exact: true })
const shot = async (name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const log = (step) => console.log(`✓ ${step}`)

try {
  // 진입 화면에서 이사업체 신청으로 간다.
  await page.goto(`${url}/partner`)
  await page.getByRole('heading', { name: '어떻게 이용하시나요?' }).waitFor()
  await page.getByRole('link', { name: '업체 가입 신청·확인' }).click()
  await page.waitForURL(/\/partner\/apply$/)

  // 승인 전에는 업체 전용 화면에 들어갈 수 없다(가드 → 신청 화면).
  await page.goto(`${url}/partner/console/profile`)
  await page.waitForURL(/\/partner\/apply$/)
  log('미신청 회원의 업체 화면 접근 → 신청 화면')

  await page.getByLabel('업체명').fill('튼튼이사')
  await button('신청 시작하기').click()
  await page.getByRole('heading', { name: '사업자 정보' }).waitFor()
  await page.getByLabel('사업자등록번호').fill('124-81-00997')
  await page.getByLabel('대표자명').fill('김대표')
  await page.getByLabel('업체 연락처').fill('010-1234-5678')
  await page.getByLabel('사업장 주소').fill('서울시 강남구 테헤란로 1')
  await button('사업자 정보 저장').click()
  await page.getByText('사업자등록번호 10자리를 확인해 주세요.').waitFor()
  await page.getByLabel('사업자등록번호').fill(businessNumber)
  await button('사업자 정보 저장').click()
  await page.getByText('사업자 정보를 저장했어요.').waitFor()
  expect(await button('심사 요청하기').isDisabled(), '증빙 전에는 제출할 수 없다')
  log('사업자 정보 입력 검증·저장')

  // 잘못된 형식은 화면에서 거르고, 올바른 증빙은 진행률과 함께 올린다.
  await page.getByLabel('증빙 파일 선택').setInputFiles({ name: 'memo.txt', mimeType: 'text/plain', buffer: Buffer.from('x') })
  await page.getByText('PDF, JPG, PNG 파일만 올릴 수 있어요.').waitFor()
  await page.getByLabel('증빙 파일 선택').setInputFiles({ name: '사업자등록증.pdf', mimeType: 'application/pdf', buffer: PDF })
  await page.getByText('사업자등록증.pdf').waitFor()
  await shot('01-apply')
  await button('심사 요청하기').click()
  await page.waitForURL(/\/partner\/status$/)
  await page.getByTestId('approval-status').filter({ hasText: '승인 대기' }).waitFor()
  log('증빙 업로드 → 제출 → 승인 대기')

  await page.goto(`${url}/partner/console`)
  await page.waitForURL(/\/partner\/status$/)
  log('승인 대기 회원의 업체 화면 접근 → 상태 화면')

  // 관리자 반려 → 사유 확인 → 고쳐 다시 제출
  const pending = await adminCall(admin, 'GET', '/api/admin/partner-applications?status=PENDING')
  const companyId = pending.content.find((item) => item.name === '튼튼이사').id
  await adminCall(admin, 'POST', `/api/admin/partner-applications/${companyId}/reject`, { reason: '사업자등록증이 흐립니다.' })
  await button('심사 결과 다시 확인').click()
  await page.getByText('사업자등록증이 흐립니다.').first().waitFor()
  await shot('02-rejected')
  await page.getByRole('link', { name: '정보 고쳐 다시 신청하기' }).click()
  await page.waitForURL(/\/partner\/apply$/)
  await page.getByText('반려 사유: 사업자등록증이 흐립니다.', { exact: false }).waitFor()
  await page.getByLabel('증빙 파일 선택').setInputFiles({ name: '선명한등록증.pdf', mimeType: 'application/pdf', buffer: PDF })
  await page.getByText('선명한등록증.pdf').waitFor()
  await button('심사 요청하기').click()
  await page.waitForURL(/\/partner\/status$/)
  await page.getByTestId('approval-status').filter({ hasText: '승인 대기' }).waitFor()
  log('관리자 반려 → 사유 표시 → 재신청')

  // 관리자 승인 → 상태 화면에서 토큰 갱신으로 PARTNER 반영 → 업체 화면
  await adminCall(admin, 'POST', `/api/admin/partner-applications/${companyId}/approve`)
  await button('심사 결과 다시 확인').click()
  await page.getByTestId('approval-status').filter({ hasText: '승인 완료' }).waitFor()
  await page.getByRole('link', { name: '업체 관리로 이동' }).click()
  await page.waitForURL(/\/partner\/console$/)
  await page.getByRole('heading', { name: '업체 대시보드' }).waitFor()
  log('관리자 승인 → 권한 갱신 → 업체 전용 화면 진입')

  // 프로필·영업 상태
  await page.getByRole('link', { name: '업체 프로필' }).click()
  await page.getByLabel('업체 연락처').fill('02-555-1234')
  await page.getByLabel('업체 소개').fill('꼼꼼한 포장이사 전문')
  await button('저장하기').click()
  await page.getByText('업체 정보를 저장했어요.').waitFor()
  await page.getByRole('group', { name: '영업 상태' }).getByRole('button', { name: '휴업' }).click()
  await page.getByRole('navigation', { name: '업체 메뉴' }).locator('..').getByText('휴업').first().waitFor()
  await shot('03-profile')
  log('프로필 수정·영업 상태 휴업')

  // 서비스 지역·이사 유형
  await page.getByRole('link', { name: '서비스 설정' }).click()
  await page.getByLabel('서울특별시', { exact: true }).check()
  await page.getByLabel('경기도', { exact: true }).check()
  await button('지역 저장').click()
  await page.getByText('서비스 지역 2곳을 저장했어요.').waitFor()
  await page.getByLabel('가정 이사', { exact: true }).check()
  await page.getByLabel('포장 이사', { exact: true }).check()
  await button('서비스 저장').click()
  await page.getByText('이사 유형과 부가 서비스를 저장했어요.').waitFor()

  // 새로고침해도 서버에 저장된 값이 보인다.
  await page.reload()
  await page.getByRole('heading', { name: '서비스 설정' }).waitFor()
  await page.getByLabel('서울특별시', { exact: true }).waitFor()
  expect(await page.getByLabel('서울특별시', { exact: true }).isChecked(), '새로고침 후 서울 유지')
  expect(await page.getByLabel('경기도', { exact: true }).isChecked(), '새로고침 후 경기 유지')
  expect(!(await page.getByLabel('부산광역시', { exact: true }).isChecked()), '고르지 않은 지역은 비어 있다')
  expect(await page.getByLabel('가정 이사', { exact: true }).isChecked(), '새로고침 후 이사 유형 유지')
  expect(await page.getByLabel('포장 이사', { exact: true }).isChecked(), '새로고침 후 부가 서비스 유지')
  await page.goto(`${url}/partner/console/profile`)
  expect((await page.getByLabel('업체 연락처').inputValue()) === '02-555-1234', '새로고침 후 연락처 유지')
  await shot('04-settings')
  log('지역·유형 저장 → 새로고침 후 유지')

  // 관리자가 서비스 이용을 정지하면 승인은 유지되고 수정은 막힌다.
  await adminCall(admin, 'PATCH', `/api/admin/partners/${companyId}/service-status`, { status: 'SUSPENDED', reason: '민원 확인 중' })
  await page.reload()
  await page.getByText('서비스 이용이 정지되어 정보를 바꿀 수 없어요.', { exact: false }).waitFor()
  expect(await button('저장하기').isDisabled(), '정지 중에는 저장할 수 없다')
  log('서비스 이용 정지 → 조회만 가능')

  console.log(JSON.stringify({ ok: true, companyId }))
} catch (error) {
  await page.screenshot({ path: `${shots ?? '.'}/partner-failure.png`, fullPage: true }).catch(() => undefined)
  throw error
} finally {
  await browser.close()
}
