// 테스트 프로필 backend와 실제 FE로 14단계 관리자 흐름을 검증한다. 관리자 작업도 모두 화면에서 한다.
// 업체 신청 → 관리자 반려 → 신청자 보완·재신청 → 관리자 승인 → PARTNER 접근 → 이용 정지 → 해제
// 사용법: node tools/e2e/admin.mjs <화면 주소> <backend 주소> <신청 회원 ID> <관리자 회원 ID> [스크린샷 폴더]
import { chromium } from 'playwright'

const [url = 'http://127.0.0.1:4173', backend = 'http://127.0.0.1:8080', applicantId = '1', adminId = '3', shots] =
  process.argv.slice(2)
const browser = await chromium.launch({ channel: 'chrome' })
const PDF = Buffer.from('%PDF-1.7\n사업자등록증\n%%EOF')

function expect(condition, message) {
  if (!condition) throw new Error(message)
}

async function pageOf(userId) {
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
  const response = await context.request.get(`${backend}/test/login/${userId}`)
  if (!response.ok()) throw new Error(`테스트 로그인 실패: ${response.status()}`)
  return context.newPage()
}

const user = await pageOf(applicantId)
const admin = await pageOf(adminId)
const btn = (page, name) => page.getByRole('button', { name, exact: true })
const shot = async (page, name) => shots && page.screenshot({ path: `${shots}/${name}.png`, fullPage: true })
const log = (step) => console.log(`✓ ${step}`)

try {
  // 일반 회원은 관리자 화면에 들어갈 수 없다.
  await user.goto(`${url}/admin`)
  await user.waitForURL((current) => current.pathname === '/')
  log('일반 회원의 관리자 화면 접근 → 홈')

  // 업체 신청
  await user.goto(`${url}/partner/apply`)
  await user.getByLabel('업체명').fill('튼튼이사')
  await btn(user, '신청 시작하기').click()
  await user.getByLabel('사업자등록번호').fill('124-81-00998')
  await user.getByLabel('대표자명').fill('김대표')
  await user.getByLabel('업체 연락처').fill('010-1234-5678')
  await user.getByLabel('사업장 주소').fill('서울시 강남구 테헤란로 1')
  await btn(user, '사업자 정보 저장').click()
  await user.getByText('사업자 정보를 저장했어요.').waitFor()
  await user.getByLabel('증빙 파일 선택').setInputFiles({ name: '흐린등록증.pdf', mimeType: 'application/pdf', buffer: PDF })
  await user.getByText('흐린등록증.pdf').waitFor()
  await btn(user, '심사 요청하기').click()
  await user.waitForURL(/\/partner\/status$/)
  log('업체 신청 제출')

  // 관리자: 대시보드 → 승인 대기 → 상세 → 반려
  await admin.goto(`${url}/admin`)
  await admin.getByRole('heading', { name: '관리자 대시보드' }).waitFor()
  expect((await admin.getByTestId('pendingApplications').innerText()).includes('1'), '승인 대기 1건')
  await admin.getByTestId('pendingApplications').click()
  await admin.waitForURL(/\/admin\/applications\?status=PENDING/)
  await admin.getByRole('link', { name: '튼튼이사' }).click()
  await admin.getByRole('heading', { name: '튼튼이사' }).waitFor()
  await admin.getByText('흐린등록증.pdf').waitFor()
  await shot(admin, '01-detail')
  await btn(admin, '반려').click()
  const rejectDialog = admin.getByRole('dialog', { name: '가입 반려' })
  await rejectDialog.getByRole('button', { name: '반려하기' }).click()
  await rejectDialog.getByText('반려 사유를 1~500자로 입력해 주세요.', { exact: false }).waitFor()
  await rejectDialog.getByLabel('반려 사유').fill('사업자등록증이 흐립니다. 선명한 파일로 다시 올려 주세요.')
  await rejectDialog.getByRole('button', { name: '반려하기' }).click()
  await admin.getByTestId('review-status').filter({ hasText: '반려' }).waitFor()
  log('관리자 화면에서 반려(사유 필수)')

  // 신청자: 사유·이력 확인 → 보완 → 재신청
  await user.reload()
  await user.getByText('사업자등록증이 흐립니다. 선명한 파일로 다시 올려 주세요.').first().waitFor()
  await user.getByRole('heading', { name: '검토 이력' }).waitFor()
  await shot(user, '02-rejected')
  await user.getByRole('link', { name: '정보 고쳐 다시 신청하기' }).click()
  await user.getByLabel('증빙 파일 선택').setInputFiles({ name: '선명한등록증.pdf', mimeType: 'application/pdf', buffer: PDF })
  await user.getByText('선명한등록증.pdf').waitFor()
  await btn(user, '심사 요청하기').click()
  await user.waitForURL(/\/partner\/status$/)
  await user.getByTestId('approval-status').filter({ hasText: '승인 대기' }).waitFor()
  log('신청자 사유 확인 → 보완 → 재신청')

  // 관리자 승인
  await admin.reload()
  await admin.getByTestId('review-status').filter({ hasText: '승인 대기' }).waitFor()
  await btn(admin, '승인').click()
  await admin.getByRole('dialog', { name: '가입 승인' }).getByRole('button', { name: '승인하기' }).click()
  await admin.getByTestId('review-status').filter({ hasText: '승인 완료' }).waitFor()
  expect(await admin.getByText('제출').count() >= 2, '재신청까지 이력에 남는다')
  log('관리자 화면에서 승인')

  // 신청자: 권한 갱신 → 업체 화면 → 서비스 설정 저장
  await btn(user, '심사 결과 다시 확인').click()
  await user.getByRole('link', { name: '업체 관리로 이동' }).click()
  await user.waitForURL(/\/partner\/console$/)
  await user.goto(`${url}/partner/console/settings`)
  await user.getByLabel('서울특별시', { exact: true }).check()
  await btn(user, '지역 저장').click()
  await user.getByText('서비스 지역 1곳을 저장했어요.').waitFor()
  log('PARTNER 권한으로 업체 기능 사용')

  // 관리자 이용 정지 → 신청자 기존 토큰으로 저장 거부
  await admin.goto(`${url}/admin/partners`)
  await admin.getByRole('row', { name: /튼튼이사/ }).getByRole('button', { name: '이용 정지' }).click()
  const suspendDialog = admin.getByRole('dialog', { name: '업체 이용 정지' })
  await suspendDialog.getByLabel('정지 사유').fill('허위 광고 신고 확인 중')
  await suspendDialog.getByRole('button', { name: '정지하기' }).click()
  await admin.getByText('‘튼튼이사’의 이용을 정지했어요.').waitFor()
  await shot(admin, '03-partners')

  await user.getByLabel('경기도', { exact: true }).check()
  await btn(user, '지역 저장').click()
  await user.getByText('서비스 이용이 정지된 업체입니다', { exact: false }).first().waitFor()
  log('관리자 이용 정지 → 기존 토큰의 업체 기능 거부')

  // 해제 → 다시 저장 가능
  await admin.getByRole('row', { name: /튼튼이사/ }).getByRole('button', { name: '정지 해제' }).click()
  await admin.getByRole('dialog', { name: '이용 정지 해제' }).getByRole('button', { name: '해제하기' }).click()
  await admin.getByText('‘튼튼이사’의 정지를 해제했어요.').waitFor()
  await btn(user, '지역 저장').click()
  await user.getByText('서비스 지역 2곳을 저장했어요.').waitFor()
  log('정지 해제 → 업체 기능 복구')

  // 대시보드 최근 기록에 감사 로그가 보인다.
  await admin.goto(`${url}/admin`)
  await admin.getByText('이용 정지 해제 · 업체', { exact: false }).waitFor()
  await shot(admin, '04-dashboard')
  log('감사 로그 확인')
  console.log(JSON.stringify({ ok: true }))
} catch (error) {
  await user.screenshot({ path: `${shots ?? '.'}/admin-user-failure.png`, fullPage: true }).catch(() => undefined)
  await admin.screenshot({ path: `${shots ?? '.'}/admin-admin-failure.png`, fullPage: true }).catch(() => undefined)
  throw error
} finally {
  await browser.close()
}
