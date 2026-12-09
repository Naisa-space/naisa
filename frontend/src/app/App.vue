<template>
  <div class="app-shell">
    <header class="app-header">
      <RouterLink class="brand" to="/" aria-label="나이사 홈">나이사</RouterLink>
      <nav class="app-nav" aria-label="주요 메뉴">
        <RouterLink class="nav-link" to="/">홈</RouterLink>
        <RouterLink class="nav-link" to="/mypage">보관함</RouterLink>
        <RouterLink class="nav-link" to="/login">로그인</RouterLink>
      </nav>
    </header>

    <main class="app-content">
      <RouterView />
    </main>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: var(--color-background);
}

.app-header {
  display: flex;
  min-height: 4rem;
  align-items: center;
  justify-content: space-between;
  padding: 0 clamp(var(--space-4), 5vw, var(--space-12));
  background: var(--color-surface);
  border-bottom: 1px solid var(--color-border);
}

.brand {
  color: var(--color-primary);
  font-size: 1.375rem;
  font-weight: 700;
  text-decoration: none;
}

.app-nav {
  display: flex;
  gap: var(--space-2);
}

.nav-link {
  padding: var(--space-2) var(--space-3);
  color: var(--color-text-muted);
  font-weight: 500;
  text-decoration: none;
  border-radius: var(--radius-button);
}

.nav-link:hover,
.nav-link.router-link-exact-active {
  color: var(--color-primary);
  background: var(--color-secondary);
}

.app-content {
  display: grid;
  min-height: calc(100vh - 4rem);
  place-items: center;
  padding: clamp(var(--space-6), 6vw, var(--space-12));
}

@media (max-width: 34rem) {
  .app-header {
    align-items: flex-start;
    flex-direction: column;
    gap: var(--space-2);
    padding-block: var(--space-3);
  }

  .app-nav {
    width: 100%;
    justify-content: space-between;
  }
}
</style>
