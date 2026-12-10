<script setup lang="ts">
import { UiBadge } from '@naisa/ui'
</script>

<template>
  <section aria-labelledby="dashboard-title">
    <header class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <div class="flex items-center gap-2">
          <UiBadge variant="role">프로젝트 대시보드</UiBadge>
          <span class="text-gray500-small">나의 이사 준비</span>
        </div>
        <h1 id="dashboard-title" class="mt-3 text-black-h1">내 프로젝트</h1>
        <p class="mt-2 text-gray700-sub">
          내가 소유하거나 참여한 프로젝트를 확인하고 워크스페이스로 이동하세요.
        </p>
      </div>
    </header>

    <div class="card-white-base mt-6 p-8" aria-live="polite">
      <p class="text-gray700-sub">프로젝트 목록을 준비하고 있어요.</p>
    </div>
  </section>
</template>
