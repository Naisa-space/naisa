import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    anonymous?: boolean
    /** workspace: 공통 헤더 없이 전체 화면을 쓴다 */
    layout?: 'workspace' | 'shared'
    /** 서비스 역할이 필요한 화면. 인증을 복구한 뒤 판단하고, 서버도 같은 권한을 다시 확인한다. */
    requiresRole?: 'PARTNER' | 'ADMIN'
  }
}
