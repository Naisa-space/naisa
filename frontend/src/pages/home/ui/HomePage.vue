<script setup lang="ts">
import { ClipboardCheck, Package, Sofa } from '@lucide/vue'
import { UiBadge } from '@naisa/ui'
import heroRoom from '@naisa/ui/assets/hero-room.webp'


const steps = [
  { icon: Sofa, title: '새 집 배치', text: '방 크기를 넣고 가구를 실제 치수로 놓아 보세요.' },
  {
    icon: Package,
    title: '이삿짐 정리',
    text: '가져갈 짐과 부피를 한눈에 정리해요.',
    soon: true,
  },
  {
    icon: ClipboardCheck,
    title: '이사 준비',
    text: '견적 비교와 처분 일정까지 이어서 챙겨요.',
    soon: true,
  },
]
</script>

<template>
  <section
    aria-labelledby="home-title"
    class="grid items-center gap-8 md:grid-cols-[45fr_55fr]"
  >
    <div>
      <h1 id="home-title" class="text-black-display">
        새집에 들어가기 전,<br />먼저 배치해 보세요
      </h1>
      <p class="mt-4 max-w-md text-gray700-sub">
        방 크기와 가구 치수만 있으면 2D와 3D로 미리 놓아 볼 수 있어요. 겹치거나 문을 막는 자리는
        바로 알려 드려요.
      </p>
      <RouterLink to="/work-spaces" class="btn btn-lg btn-evergreen-primary mt-8">
        내 프로젝트 시작하기
      </RouterLink>
      <RouterLink to="/mibt" class="btn btn-lg btn-green50-secondary mt-3 sm:ml-3 sm:mt-8">
        MIBT 검사
      </RouterLink>
      <p class="mt-6 text-gray700-psm">
        이사업체이신가요?
        <RouterLink to="/partner" class="text-evergreen-a">업체 서비스 시작하기</RouterLink>
      </p>
    </div>
    <img
      :src="heroRoom"
      alt="상자 캐릭터 남이사가 거실에서 이삿짐을 나르는 미니어처 방"
      width="1280"
      height="1040"
      class="h-auto w-full object-contain"
    />
  </section>

  <ol class="mt-12 grid gap-4 md:grid-cols-3">
    <li v-for="step in steps" :key="step.title" class="card-white-base p-6">
      <component :is="step.icon" class="size-6 text-evergreen" aria-hidden="true" />
      <h2 class="mt-4 flex items-center gap-2 text-black-h3">
        {{ step.title }}
        <UiBadge v-if="step.soon">준비 중</UiBadge>
      </h2>
      <p class="mt-1 text-gray700-psm">{{ step.text }}</p>
    </li>
  </ol>
</template>
