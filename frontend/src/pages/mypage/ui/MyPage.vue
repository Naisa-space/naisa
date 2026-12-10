<script setup lang="ts">
import characterWave from '@naisa/ui/assets/character-wave.webp'

import { useWorkspaceStore } from '@/entities/workspace'

const library = useWorkspaceStore()
void library.load()
</script>

<template>
  <section
    aria-labelledby="mypage-title"
    class="card-white-base mx-auto flex max-w-3xl items-center gap-8 p-8 max-sm:flex-col max-sm:text-center"
  >
    <img
      :src="characterWave"
      alt=""
      width="480"
      height="480"
      class="size-48 shrink-0 object-contain"
    />
    <div>
      <h1 id="mypage-title" class="text-black-h1">마이페이지</h1>
      <!-- 내 정보 조회·수정은 이슈 #7에서 연결한다. -->
      <p class="mt-2 text-gray700-sub">로그인이 연결되면 내 정보를 여기에서 볼 수 있어요.</p>
      <p v-if="library.status === 'ready'" class="mt-6 text-gray700-psm">
        이 브라우저에 저장한 워크스페이스 {{ library.items.length }}개
      </p>
      <RouterLink to="/work-spaces" class="btn btn-md btn-green50-secondary mt-4">
        워크스페이스 보기
      </RouterLink>
    </div>
  </section>
</template>
