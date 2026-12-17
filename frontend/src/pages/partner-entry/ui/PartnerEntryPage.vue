<script setup lang="ts">
import { Building2, House } from '@lucide/vue'
import { UiBadge } from '@naisa/ui'
import { computed } from 'vue'

import { useAuthStore } from '@/entities/user'

/**
 * 서비스 진입. 일반 사용자는 프로젝트로, 이사업체는 가입 신청·상태·업체 관리로 간다.
 * 로그인이 필요한 화면은 라우터 가드가 기존 카카오 로그인으로 보낸 뒤 돌아오게 한다.
 */
const auth = useAuthStore()
void auth.checkAuth()

const role = computed(() => (auth.status === 'authenticated' ? auth.user?.role : undefined))
const partnerTarget = computed(() =>
  role.value === 'PARTNER'
    ? { to: '/partner/console', label: '업체 관리로 이동' }
    : { to: '/partner/apply', label: role.value ? '업체 가입 신청·확인' : '카카오로 시작하기' },
)
</script>

<template>
  <section aria-labelledby="entry-title">
    <h1 id="entry-title" class="text-black-h1">어떻게 이용하시나요?</h1>
    <p class="mt-2 text-gray700-sub">같은 카카오 계정으로 이사 준비와 이사업체 서비스를 이용할 수 있어요.</p>

    <div class="mt-8 grid gap-4 md:grid-cols-2">
      <article class="card-white-base flex flex-col p-6" aria-labelledby="entry-user">
        <House class="size-8 text-evergreen" aria-hidden="true" />
        <h2 id="entry-user" class="mt-4 text-black-h2">이사를 준비해요</h2>
        <p class="mt-2 flex-1 text-gray700-psm">
          새집 평면도에 가구를 배치하고 이삿짐과 예상 부피를 정리해요.
        </p>
        <RouterLink to="/work-spaces" class="btn btn-lg btn-evergreen-primary mt-6">
          일반 사용자로 시작하기
        </RouterLink>
      </article>

      <article class="card-white-base flex flex-col p-6" aria-labelledby="entry-partner">
        <Building2 class="size-8 text-evergreen" aria-hidden="true" />
        <h2 id="entry-partner" class="mt-4 flex items-center gap-2 text-black-h2">
          이사업체예요
          <UiBadge v-if="role === 'PARTNER'" variant="confirmed">승인 완료</UiBadge>
        </h2>
        <p class="mt-2 flex-1 text-gray700-psm">
          사업자 정보와 증빙을 등록하면 운영팀 승인 후 업체 전용 화면에서 프로필과 서비스 지역을 관리해요.
        </p>
        <RouterLink :to="partnerTarget.to" class="btn btn-lg btn-white-outline mt-6">
          {{ partnerTarget.label }}
        </RouterLink>
      </article>
    </div>
  </section>
</template>
