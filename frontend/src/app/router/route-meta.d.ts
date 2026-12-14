import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    anonymous?: boolean
    /** workspace: 공통 헤더 없이 전체 화면을 쓴다 */
    layout?: 'workspace' | 'shared'
  }
}
