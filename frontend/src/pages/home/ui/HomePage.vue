<script setup lang="ts"></script>

<template>
  <section class="page-card hero" aria-labelledby="home-title">
    <p class="eyebrow">이사 전, 새집을 먼저 살아보세요</p>
    <h1 id="home-title" class="page-title">평면도에서 시작하는 나의 이사</h1>
    <p class="page-description">
      새집의 평면도와 가구를 한곳에서 배치하고, 남이사 AI와 이사 준비를 이어가세요.
    </p>
    <div class="actions">
      <RouterLink class="primary-link" to="/login">새 평면도 등록</RouterLink>
      <RouterLink class="secondary-link" to="/mypage">보관함 보기</RouterLink>
    </div>
  </section>
</template>

<style scoped>
.hero {
  padding-block: clamp(var(--space-8), 8vw, 5rem);
  text-align: center;
}

.eyebrow {
  margin: 0 0 var(--space-3);
  color: var(--color-primary);
  font-weight: 700;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--space-3);
  margin-top: var(--space-8);
}

.secondary-link {
  display: inline-flex;
  min-height: 2.5rem;
  align-items: center;
  padding: 0 var(--space-4);
  color: var(--color-primary);
  font-weight: 500;
  text-decoration: none;
  background: var(--color-secondary);
  border-radius: var(--radius-button);
}
</style>
