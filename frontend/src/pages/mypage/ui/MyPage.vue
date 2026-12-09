<script setup lang="ts"></script>

<template>
  <section class="page-card" aria-labelledby="storage-title">
    <h1 id="storage-title" class="page-title">보관함</h1>
    <p class="page-description">아직 저장된 작업이 없습니다. 새 평면도를 등록해 시작해 보세요.</p>
    <RouterLink class="primary-link action" to="/login">새 평면도 등록</RouterLink>
  </section>
</template>

<style scoped>
.action {
  margin-top: var(--space-6);
}
</style>
