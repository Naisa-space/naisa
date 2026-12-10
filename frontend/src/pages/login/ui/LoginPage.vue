<script setup lang="ts">
import { UiButton } from '@naisa/ui'
import loginCharacters from '@naisa/ui/assets/login-characters.webp'
</script>

<template>
  <section
    aria-labelledby="login-title"
    class="card-white-base mx-auto grid max-w-4xl items-center overflow-hidden md:grid-cols-[11fr_9fr]"
  >
    <img
      :src="loginCharacters"
      alt="초록 담요 위에 나란히 앉은 노란 상자와 주황 상자 캐릭터"
      width="1000"
      height="638"
      class="h-auto w-full object-contain p-4"
    />
    <div class="p-8 md:py-20 md:pr-12">
      <h1 id="login-title" class="text-black-h1">우리 같이 이사해요</h1>
      <p class="mt-2 text-gray700-sub">로그인하고 새집 배치를 이어서 준비하세요.</p>
      <!-- 카카오 로그인 동작은 이슈 #7에서 연결한다. -->
      <UiButton size="lg" class="mt-8 w-full" disabled>카카오 로그인 준비 중</UiButton>
      <p class="mt-4 text-center text-sm">
        <RouterLink to="/work-spaces/new" class="text-evergreen-a">
          로그인 없이 배치해 보기
        </RouterLink>
      </p>
    </div>
  </section>
</template>
