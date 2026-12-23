import { createRouter, createWebHistory } from 'vue-router'

import { createAuthGuard } from './authGuard'

export const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  scrollBehavior(to) {
    return to.hash ? { el: to.hash } : { top: 0 }
  },
  routes: [
    {
      path: '/',
      name: 'home',
      component: () => import('@/pages/home').then((m) => m.HomePage),
    },
    {
      path: '/work-spaces',
      name: 'work-spaces',
      component: () => import('@/pages/work-spaces').then((m) => m.WorkSpacesPage),
      meta: { requiresAuth: true },
    },
    {
      // 서버 프로젝트 ID를 워크스페이스 식별자로 사용한다.
      path: '/work-spaces/:id',
      name: 'workspace',
      component: () => import('@/pages/workspace').then((m) => m.WorkspacePage),
      props: true,
      meta: { layout: 'workspace', requiresAuth: true },
    },
    {
      // 워크스페이스(=프로젝트)의 이삿짐 목록. 서버 프로젝트 ID만 사용한다.
      path: '/work-spaces/:id(\\d+)/moving-items',
      name: 'moving-inventory',
      component: () => import('@/pages/moving-inventory').then((m) => m.MovingInventoryPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 프로젝트의 이사 견적 요청. 서버 프로젝트 ID만 쓴다.
      path: '/work-spaces/:id(\\d+)/quotes',
      name: 'quote-requests',
      component: () => import('@/pages/quote-requests').then((m) => m.QuoteRequestsPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      path: '/work-spaces/:id(\\d+)/quotes/:requestId(\\d+)/edit',
      name: 'quote-request-edit',
      component: () => import('@/pages/quote-request-edit').then((m) => m.QuoteRequestEditPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      path: '/work-spaces/:id(\\d+)/quotes/:requestId(\\d+)',
      name: 'quote-request-detail',
      component: () => import('@/pages/quote-request-detail').then((m) => m.QuoteRequestDetailPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 17단계 받은 견적. 요청 상세에서 들어온다.
      path: '/work-spaces/:id(\\d+)/quotes/:requestId(\\d+)/offers',
      name: 'received-offers',
      component: () => import('@/pages/received-offers').then((m) => m.ReceivedOffersPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      path: '/work-spaces/:id(\\d+)/quotes/:requestId(\\d+)/offers/compare',
      name: 'offer-compare',
      component: () => import('@/pages/offer-compare').then((m) => m.OfferComparePage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      path: '/work-spaces/:id(\\d+)/quotes/:requestId(\\d+)/offers/:offerId(\\d+)',
      name: 'received-offer',
      component: () => import('@/pages/received-offer').then((m) => m.ReceivedOfferPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 사용자·업체 공통 알림
      path: '/notifications',
      name: 'notifications',
      component: () => import('@/pages/notifications').then((m) => m.NotificationsPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/matches',
      name: 'my-matches',
      component: () => import('@/pages/match-history').then((m) => m.MatchHistoryPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/work-spaces/:id(\\d+)/matches',
      name: 'match-history',
      component: () => import('@/pages/match-history').then((m) => m.MatchHistoryPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 고른 업체의 수락 대기·확정·취소·진행 상태
      path: '/work-spaces/:id(\\d+)/matches/:matchId(\\d+)',
      name: 'match-detail',
      component: () => import('@/pages/match-detail').then((m) => m.MatchDetailPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 이사를 마친 매칭의 업체 리뷰
      path: '/work-spaces/:id(\\d+)/matches/:matchId(\\d+)/review',
      name: 'company-review',
      component: () => import('@/pages/company-review').then((m) => m.CompanyReviewPage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 로그인한 회원이 보는 이사업체 프로필과 리뷰
      path: '/partners/:companyId(\\d+)',
      name: 'company-profile',
      component: () => import('@/pages/company-profile').then((m) => m.CompanyProfilePage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      // 일반 사용자·이사업체 진입. 로그인 없이 볼 수 있다.
      path: '/partner',
      name: 'partner-entry',
      component: () => import('@/pages/partner-entry').then((m) => m.PartnerEntryPage),
    },
    {
      path: '/partner/apply',
      name: 'partner-apply',
      component: () => import('@/pages/partner-apply').then((m) => m.PartnerApplyPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/partner/status',
      name: 'partner-status',
      component: () => import('@/pages/partner-status').then((m) => m.PartnerStatusPage),
      meta: { requiresAuth: true },
    },
    {
      // 승인된 이사업체 전용. 하위 화면도 같은 역할이 필요하다(meta는 합쳐진다).
      path: '/partner/console',
      component: () => import('@/pages/partner-console').then((m) => m.PartnerConsolePage),
      meta: { requiresAuth: true, requiresRole: 'PARTNER' },
      children: [
        {
          path: '',
          name: 'partner-home',
          component: () => import('@/pages/partner-home').then((m) => m.PartnerHomePage),
        },
        {
          path: 'profile',
          name: 'partner-profile',
          component: () => import('@/pages/partner-profile').then((m) => m.PartnerProfilePage),
        },
        {
          path: 'settings',
          name: 'partner-settings',
          component: () => import('@/pages/partner-settings').then((m) => m.PartnerSettingsPage),
        },
        {
          path: 'requests',
          name: 'partner-requests',
          component: () => import('@/pages/partner-requests').then((m) => m.PartnerRequestsPage),
        },
        {
          path: 'requests/:requestId(\\d+)',
          name: 'partner-request-detail',
          component: () => import('@/pages/partner-request-detail').then((m) => m.PartnerRequestDetailPage),
          props: true,
        },
        {
          path: 'requests/:requestId(\\d+)/offer',
          name: 'partner-offer-create',
          component: () => import('@/pages/partner-offer-edit').then((m) => m.PartnerOfferEditPage),
          props: true,
        },
        {
          path: 'offers',
          name: 'partner-offers',
          component: () => import('@/pages/partner-offers').then((m) => m.PartnerOffersPage),
        },
        {
          path: 'offers/:offerId(\\d+)',
          name: 'partner-offer',
          component: () => import('@/pages/partner-offer').then((m) => m.PartnerOfferPage),
          props: true,
        },
        {
          path: 'offers/:offerId(\\d+)/edit',
          name: 'partner-offer-edit',
          component: () => import('@/pages/partner-offer-edit').then((m) => m.PartnerOfferEditPage),
          props: true,
        },
        {
          path: 'matches',
          name: 'partner-matches',
          component: () => import('@/pages/partner-matches').then((m) => m.PartnerMatchesPage),
        },
        {
          path: 'moves',
          name: 'partner-moves',
          component: () => import('@/pages/partner-moves').then((m) => m.PartnerMovesPage),
        },
        {
          path: 'history',
          name: 'partner-match-history',
          component: () => import('@/pages/partner-match-history').then((m) => m.PartnerMatchHistoryPage),
        },
        {
          path: 'reviews',
          name: 'partner-reviews',
          component: () => import('@/pages/partner-reviews').then((m) => m.PartnerReviewsPage),
        },
        {
          path: 'matches/:matchId(\\d+)',
          name: 'partner-match',
          component: () => import('@/pages/partner-match').then((m) => m.PartnerMatchPage),
          props: true,
        },
      ],
    },
    {
      // 서비스 역할 ADMIN 전용. 화면 진입만 막고, API는 서버가 따로 확인한다.
      path: '/admin',
      component: () => import('@/pages/admin-console').then((m) => m.AdminConsolePage),
      meta: { requiresAuth: true, requiresRole: 'ADMIN' },
      children: [
        {
          path: '',
          name: 'admin-dashboard',
          component: () => import('@/pages/admin-dashboard').then((m) => m.AdminDashboardPage),
        },
        {
          path: 'applications',
          name: 'admin-applications',
          component: () => import('@/pages/admin-applications').then((m) => m.AdminApplicationsPage),
        },
        {
          path: 'applications/:companyId(\\d+)',
          name: 'admin-application',
          component: () => import('@/pages/admin-application').then((m) => m.AdminApplicationPage),
          props: true,
        },
        {
          path: 'partners',
          name: 'admin-partners',
          component: () => import('@/pages/admin-partners').then((m) => m.AdminPartnersPage),
        },
        {
          path: 'quotes',
          name: 'admin-quotes',
          component: () => import('@/pages/admin-quotes').then((m) => m.AdminQuotesPage),
        },
        {
          path: 'quotes/:requestId(\\d+)',
          name: 'admin-quote',
          component: () => import('@/pages/admin-quote').then((m) => m.AdminQuotePage),
          props: true,
        },
        {
          path: 'matches',
          name: 'admin-matches',
          component: () => import('@/pages/admin-matches').then((m) => m.AdminMatchesPage),
        },
        {
          path: 'matches/:matchId(\\d+)',
          name: 'admin-match',
          component: () => import('@/pages/admin-match').then((m) => m.AdminMatchPage),
          props: true,
        },
        {
          path: 'reports',
          name: 'admin-reports',
          component: () => import('@/pages/admin-reports').then((m) => m.AdminReportsPage),
        },
        {
          path: 'reports/:reportId(\\d+)',
          name: 'admin-report',
          component: () => import('@/pages/admin-report').then((m) => m.AdminReportPage),
          props: true,
        },
        {
          path: 'inquiries/:inquiryId(\\d+)/workspace',
          name: 'admin-inquiry-workspace',
          component: () => import('@/pages/admin-inquiry-workspace').then((m) => m.AdminInquiryWorkspacePage),
        },
        {
          path: 'inquiries',
          name: 'admin-inquiries',
          component: () => import('@/pages/admin-inquiries').then((m) => m.AdminInquiriesPage),
        },
        {
          path: 'stats',
          name: 'admin-stats',
          component: () => import('@/pages/admin-stats').then((m) => m.AdminStatsPage),
        },
        {
          path: 'visits',
          name: 'admin-visits',
          component: () => import('@/pages/admin-visits').then((m) => m.AdminVisitsPage),
        },
      ],
    },
    {
      // 협업자 초대 링크. 로그인하지 않았으면 로그인한 뒤 돌아온다.
      path: '/invite/:code',
      name: 'invite',
      component: () => import('@/pages/invite').then((m) => m.InvitePage),
      props: true,
      meta: { requiresAuth: true },
    },
    {
      path: '/shared/layouts/:token',
      name: 'shared-layout',
      component: () => import('@/pages/shared-layout').then((m) => m.SharedLayoutPage),
      props: true,
      meta: { anonymous: true, layout: 'shared' },
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/pages/login').then((m) => m.LoginPage),
    },
    {
      // 문의·피드백(#181). 로그인하지 않아도 보낼 수 있다.
      path: '/inquiry',
      name: 'inquiry',
      component: () => import('@/pages/inquiry').then((m) => m.InquiryPage),
    },
    {
      path: '/signup',
      name: 'signup',
      component: () => import('@/pages/signup').then((m) => m.SignupPage),
    },
    {
      path: '/auth/callback',
      name: 'auth-callback',
      component: () => import('@/pages/auth-callback').then((m) => m.AuthCallbackPage),
    },
    {
      path: '/mypage',
      name: 'mypage',
      component: () => import('@/pages/mypage').then((m) => m.MyPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt',
      name: 'mibt-intro',
      component: () => import('@/pages/mibt-intro').then((m) => m.MibtIntroPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt/onboarding',
      name: 'mibt-onboarding',
      component: () => import('@/pages/mibt-intro').then((m) => m.MibtIntroPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt/test/:mode(quick|detailed)',
      name: 'mibt-test',
      component: () => import('@/pages/mibt-test').then((m) => m.MibtTestPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/mibt/results/:resultId(\\d+)',
      name: 'mibt-result',
      component: () => import('@/pages/mibt-result').then((m) => m.MibtResultPage),
      meta: { requiresAuth: true },
    },
    {
      path: '/signup/complete',
      name: 'signup-complete',
      component: () => import('@/pages/signup-complete').then((m) => m.SignupCompletePage),
      meta: { requiresAuth: true },
    },
  ],
})

router.beforeEach(createAuthGuard())
