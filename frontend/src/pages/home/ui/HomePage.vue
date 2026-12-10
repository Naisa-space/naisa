<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/entities/user'
import roomIllustration from './room-illustration.svg'

const auth = useAuthStore()
const startPath = computed(() => auth.status === 'authenticated' ? '/mypage' : '/login')
</script>

<template>
  <div class="intro-page">
    <section id="home" class="hero" aria-labelledby="home-title">
      <div class="hero-copy">
        <p class="eyebrow">A NEW PLACE, A NEW CHAPTER</p>
        <h1 id="home-title">이사할 집에,<br /><em>내 일상을 미리.</em></h1>
        <p class="lead">가구가 딱 맞을까, 무엇부터 준비할까?<br />새 집을 그려보면, 막막한 이사가 가벼워져요.</p>
        <RouterLink class="primary-link hero-action" :to="startPath">새 집 미리 배치하기</RouterLink>
        <p class="note">작은 방 하나부터, 나다운 공간의 시작</p>
      </div>
      <div class="visual">
        <div class="visual-tag visual-tag-top">나의 새로운 공간<strong>햇살이 머무는 거실</strong></div>
        <img class="room" :src="roomIllustration" alt="세이지 그린 소파와 이삿짐 상자가 있는 아이소메트릭 미니어처 거실" />
        <div class="visual-tag visual-tag-bottom"><span class="check" aria-hidden="true">✓</span><span>이삿짐 정리도 자연스럽게<strong>배치한 가구가 목록으로 쏙!</strong></span></div>
        <p class="caption">YOUR SPACE, BEAUTIFULLY PLANNED.</p>
      </div>
    </section>
    <section id="journey" class="journey" aria-labelledby="journey-title">
      <div class="section-heading"><h2 id="journey-title">설렘만 남도록, 준비는 차근차근.</h2><span>이사 준비의 모든 순간을 함께해요</span></div>
      <div class="steps">
        <article class="step"><span class="step-icon" aria-hidden="true">⌂</span><div><h3><small>01</small>새 집 그려보기</h3><p>우리 집에 맞게 가구를 놓고<br />공간의 가능성을 발견해요.</p></div></article>
        <article class="step"><span class="step-icon" aria-hidden="true">▣</span><div><h3><small>02</small>이삿짐 한눈에</h3><p>가져갈 것과 비울 것을 정리해<br />더 가볍게 출발해요.</p></div></article>
        <article class="step"><span class="step-icon" aria-hidden="true">✓</span><div><h3><small>03</small>꼼꼼하게 이사 준비</h3><p>잊기 쉬운 할 일까지 챙기고<br />새로운 일상을 맞이해요.</p></div></article>
      </div>
      <p class="future-note">이삿짐 정리와 준비 도구는 순차적으로 제공될 예정입니다.</p>
    </section>
    <section id="guide" class="bottom-bar" aria-label="남이사 AI 안내"><p><strong>이사가 처음이어도 괜찮아요.</strong> 궁금한 건 AI 도우미 남이사에게 물어보세요.</p><span>남이사 AI · 준비 중</span></section>
    <footer class="intro-footer"><span>naisa · 새로운 공간, 나다운 시작.</span><span>DESIGN CONCEPT · 2026</span></footer>
  </div>
</template>

<style scoped>
.intro-page { max-width: 1240px; margin: auto; padding: 0 32px; }
.hero { min-height: 570px; display: grid; grid-template-columns: 45% 55%; align-items: center; }
.hero-copy { padding: 24px 0; }
.eyebrow { display: flex; align-items: center; gap: 10px; color: var(--color-text-subtle); font-size: 12px; font-weight: 600; letter-spacing: .16em; }
.eyebrow::before { width: 28px; height: 1px; background: var(--color-text-subtle); content: ''; }
h1 { margin: 24px 0; color: var(--color-text); font-size: clamp(40px, 4vw, 55px); font-weight: 700; letter-spacing: -.06em; line-height: 1.3; }
h1 em { color: var(--color-primary); font-style: normal; }
.lead { margin: 0 0 30px; color: var(--color-text-muted); font-size: 16px; line-height: 1.9; }
.hero-action { min-height: 52px; padding: 0 27px; }
.note { margin: 15px 0 0; color: var(--color-text-subtle); font-size: 12px; }
.visual { position: relative; min-width: 0; }
.visual::before { position: absolute; z-index: -1; inset: 8% 2% 0; border-radius: 50%; background: radial-gradient(ellipse, var(--color-secondary), transparent 68%); content: ''; }
.room { width: 100%; height: auto; object-fit: contain; filter: drop-shadow(0 26px 22px rgb(46 65 49 / 9%)); }
.visual-tag { position: absolute; padding: 12px 16px; border: 1px solid var(--color-border); border-radius: 12px; color: var(--color-text-muted); background: var(--color-surface); box-shadow: var(--shadow-card); font-size: 12px; }
.visual-tag strong { display: block; margin-top: 4px; color: var(--color-primary); font-size: 14px; }
.visual-tag-top { top: 8%; right: 3%; }
.visual-tag-bottom { bottom: 10%; left: 2%; display: flex; align-items: center; gap: 12px; }
.check { display: grid; width: 30px; height: 30px; place-items: center; border-radius: 50%; background: var(--color-secondary); color: var(--color-primary); }
.caption { margin: -12px 0 0; color: var(--color-text-subtle); font-size: 11px; letter-spacing: .15em; text-align: center; }
.journey { padding: 30px 0 44px; border-top: 1px solid var(--color-border); }
.section-heading { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 23px; }
.section-heading h2 { margin: 0; font-size: 21px; font-weight: 700; }
.section-heading span { color: var(--color-text-subtle); font-size: 12px; }
.steps { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 18px; }
.step { display: flex; align-items: center; gap: 20px; padding: 24px; border: 1px solid var(--color-border); border-radius: var(--radius-card); background: var(--color-surface); box-shadow: var(--shadow-card); }
.step-icon { display: grid; width: 54px; height: 54px; flex: none; place-items: center; border-radius: 14px; color: var(--color-primary); background: var(--color-secondary); font-size: 25px; }
.step h3 { margin: 0 0 8px; font-size: 16px; font-weight: 600; }
.step small { margin-right: 8px; color: var(--color-text-subtle); font-size: 11px; }
.step p { margin: 0; color: var(--color-text-muted); font-size: 13px; line-height: 1.65; }
.future-note { margin: 14px 0 0; color: var(--color-text-subtle); font-size: 12px; }
.bottom-bar { display: flex; align-items: center; justify-content: space-between; gap: 24px; margin-bottom: 35px; padding: 23px 28px; border-radius: 12px; background: var(--color-secondary); }
.bottom-bar p { margin: 0; color: var(--color-text-muted); font-size: 14px; }
.bottom-bar strong { color: var(--color-text); }
.bottom-bar span { color: var(--color-primary); font-size: 13px; font-weight: 600; white-space: nowrap; }
.intro-footer { display: flex; justify-content: space-between; gap: 16px; padding: 20px 0 28px; border-top: 1px solid var(--color-border); color: var(--color-text-subtle); font-size: 11px; }
@media (max-width: 850px) { .hero { grid-template-columns: 1fr; padding: 40px 0; text-align: center; } .eyebrow { justify-content: center; } .visual { width: min(100%, 570px); margin: 24px auto 0; } .steps { grid-template-columns: 1fr; } }
@media (max-width: 520px) { .intro-page { padding: 0 20px; } .hero { min-height: 0; } h1 { font-size: 40px; } .lead { font-size: 14px; } .visual-tag { padding: 8px; font-size: 10px; } .visual-tag strong { font-size: 11px; } .section-heading span { display: none; } .bottom-bar, .intro-footer { flex-direction: column; align-items: flex-start; } }
</style>
