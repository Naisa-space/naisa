<script setup lang="ts">
import {
  ArrowRight,
  Box,
  Check,
  ClipboardCheck,
  DoorOpen,
  History,
  Link2,
  Mail,
  MessageCircle,
  MousePointerClick,
  Package,
  Ruler,
  Sofa,
  Sparkles,
  Truck,
  Users,
} from '@lucide/vue'
import characterWave from '@naisa/ui/assets/character-wave.webp'
import { onBeforeUnmount, onMounted, ref } from 'vue'

import collaborationShot from '../assets/workspace-collaboration.webp'
import editor2dShot from '../assets/workspace-2d.webp'
import editor3dShot from '../assets/workspace-3d.webp'
import { BrandLogo } from '@/shared/ui'

import HomeDemo from './HomeDemo.vue'

/** 바꾸기 쉽게 라우트와 이미지를 맨 위에 모은다. 이미지는 실제 편집 화면 캡처다(docs/assets/workspace). */
const ROUTES = {
  start: '/work-spaces',
  try: '#try',
  mibt: '/mibt',
  partner: '/partner',
} as const
const IMAGES = {
  editor3d: editor3dShot,
  editor2d: editor2dShot,
  collaboration: collaborationShot,
  character: characterWave,
} as const

const heroChips = [
  { icon: Box, label: '2D·3D 편집' },
  { icon: DoorOpen, label: '문 간섭 알림' },
  { icon: Link2, label: '링크 공유' },
]

const steps = [
  { title: '방 크기 입력', text: '방의 가로·세로와 문·창문 위치를 mm로 넣어요. 도면 사진으로 시작할 수도 있어요.' },
  { title: '내 가구 배치', text: '지금 쓰는 가구를 실제 치수로 놓아요. 겹치거나 문을 막으면 바로 알려 드려요.' },
  { title: '링크 공유', text: '가족이나 이사업체에 링크를 보내면 로그인 없이 배치도를 볼 수 있어요.' },
]

const aiActions = [
  { label: '가구 배치 추천', text: '기존에 넣으신 가구들로만 배치 조합을 해 줘요.' },
  { label: '남이사 대신 도와주기', text: '창문과 문 열리는 방향을 보고 필요한 가구까지 골라 놓아요.' },
]

const collaboration = [
  { icon: Users, title: '함께 편집', text: '초대한 사람과 같은 배치도를 동시에 고쳐요. 누가 어디를 보는지 표시돼요.' },
  { icon: History, title: '버전 기록', text: '저장한 시점으로 언제든 돌아갈 수 있어요.' },
  { icon: Link2, title: '보기 전용 공유', text: '편집 권한 없이 배치도만 보여 줄 수 있어요.' },
]

const partnerFlow = ['견적 요청', '업체 견적 비교', '업체 선택', '이사 후 리뷰']

const faqs = [
  {
    q: '치수는 어떤 단위로 넣나요?',
    a: '방과 가구 모두 mm 단위로 넣어요. 2D와 3D가 같은 치수를 쓰기 때문에 화면에서 보이는 그대로 겹침과 문 간섭을 확인할 수 있어요.',
  },
  {
    q: '가구 치수를 모르면 어떻게 하나요?',
    a: '흔한 제품 크기로 시작하는 기본 가구가 있어요. 놓은 뒤 실측값으로 바꾸면 되고, 사진으로 가구를 넣을 수도 있어요.',
  },
  {
    q: '공유 링크를 받은 사람도 가입해야 하나요?',
    a: '아니요. 보기 전용 공유 링크는 로그인 없이 열 수 있어요. 함께 편집하려면 초대를 받아 로그인해야 해요.',
  },
  {
    q: '남이사(AI)의 추천은 바로 적용되나요?',
    a: '아니요. 추천은 미리보기로만 보여 주고, 허용하면 원래 페이지는 그대로 둔 채 새 페이지로 만들어요. 실행 취소로 되돌릴 수도 있어요.',
  },
]

const stageFlat = ref(false)

/** 스크롤해서 보이는 섹션을 천천히 올린다. 동작 감소 설정이면 바로 보여 준다. */
const root = ref<HTMLElement>()
let observer: IntersectionObserver | undefined
onMounted(() => {
  const targets = root.value?.querySelectorAll<HTMLElement>('[data-reveal]') ?? []
  const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches
  if (reduce || typeof IntersectionObserver === 'undefined') {
    targets.forEach((target) => target.classList.add('is-visible'))
    return
  }
  observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        entry.target.classList.add('is-visible')
        observer?.unobserve(entry.target)
      }
    },
    { threshold: 0.15 },
  )
  targets.forEach((target) => observer!.observe(target))
})
onBeforeUnmount(() => observer?.disconnect())
</script>

<template>
  <div ref="root" class="home">
    <!-- 히어로: 가운데 큰 제목 + 아래 대형 무대 -->
    <section class="hero" aria-labelledby="home-title">
      <p class="chip">이사 전 가구 배치, 미리 확인하세요</p>
      <h1 id="home-title" class="hero-title">
        새집에 들어가기 전,<br /><mark class="marker">먼저 배치</mark>해 보세요
      </h1>
      <p class="hero-sub">
        방 크기와 가구 치수만 있으면 2D와 3D로 미리 놓아 볼 수 있어요.<br />
        겹치거나 문을 막는 자리는 바로 알려 드려요.
      </p>
      <div class="hero-actions">
        <RouterLink :to="ROUTES.start" class="button button-primary">
          내 프로젝트 시작하기 <ArrowRight class="icon" aria-hidden="true" />
        </RouterLink>
        <RouterLink :to="ROUTES.mibt" class="button button-soft">MIBT 검사</RouterLink>
      </div>
      <p class="partner-link">
        이사업체이신가요?
        <RouterLink :to="ROUTES.partner">업체 서비스 시작하기</RouterLink>
      </p>
    </section>

    <!-- 마우스를 올리거나 화면을 누르면 기울어진 화면이 정면으로 펴진다. -->
    <section
      class="stage"
      :class="{ 'is-flat': stageFlat }"
      aria-label="나이사 편집 화면"
      @pointerenter="(event) => event.pointerType === 'mouse' && (stageFlat = true)"
      @pointerleave="(event) => event.pointerType === 'mouse' && (stageFlat = false)"
      @click="stageFlat = true"
    >
      <div class="stage-glow" aria-hidden="true" />
      <figure class="browser">
        <div class="browser-bar" aria-hidden="true"><span /><span /><span /></div>
        <img
          :src="IMAGES.editor3d"
          alt="나이사 3D 편집 화면. 거실과 침실에 소파·침대·옷장이 놓여 있고, 겹친 가구를 알려 준다."
          width="1200"
          height="750"
        />
      </figure>
      <img :src="IMAGES.character" alt="" class="character-sticker" aria-hidden="true" />
      <p class="sticker">웹에서 만들고, 링크로 공유</p>
      <nav class="pill-bar" aria-label="주요 기능">
        <span class="pill-logo"><BrandLogo tone="light" :height="26" /></span>
        <span v-for="chip in heroChips" :key="chip.label" class="pill">
          <component :is="chip.icon" class="icon" aria-hidden="true" /> {{ chip.label }}
        </span>
        <a :href="ROUTES.try" class="pill pill-yellow">바로 체험하기</a>
      </nav>
    </section>

    <!-- 기능 벤토 -->
    <section class="section" aria-labelledby="features-title" data-reveal>
      <h2 id="features-title" class="section-title">이사 준비, 한곳에서 이어져요</h2>
      <div class="bento">
        <article class="card card-main">
          <div class="card-head">
            <Sofa class="card-icon" aria-hidden="true" />
            <h3>새 집 배치</h3>
            <p>방 크기를 넣고 가구를 실제 치수로 놓아 보세요. 문이 열리는 자리와 지나갈 길까지 함께 봐요.</p>
          </div>
          <img
            :src="IMAGES.editor2d"
            alt="2D 평면도 편집 화면. 거실과 침실의 문 열리는 범위가 점선으로 보인다."
            width="1200"
            height="750"
            class="card-shot"
          />
        </article>
        <article class="card card-dark">
          <Package class="card-icon" aria-hidden="true" />
          <h3>이삿짐 정리</h3>
          <p>가져갈 짐과 부피를 한눈에 정리해요. 배치한 가구를 그대로 이삿짐 목록으로 이어요.</p>
        </article>
        <article class="card">
          <ClipboardCheck class="card-icon" aria-hidden="true" />
          <h3>이사 준비</h3>
          <p>견적 비교와 처분 일정까지 이어서 챙겨요.</p>
        </article>
      </div>
    </section>

    <!-- 체험하기: 메인에서 바로 가구를 끌어 본다. -->
    <section id="try" class="section" aria-labelledby="try-title" data-reveal>
      <p class="eyebrow"><MousePointerClick class="icon" aria-hidden="true" /> 로그인 없이 체험</p>
      <h2 id="try-title" class="section-title">지금 여기서 직접 놓아 보세요</h2>
      <p class="section-sub">
        도면의 가구를 끌어 옮기고, 오른쪽으로 끌면 카드가 돼요. 카드를 다시 도면에 놓으면 그 자리에 배치돼요.
        체험한 내용은 저장되지 않아요.
      </p>
      <HomeDemo />
    </section>

    <!-- 사용 순서 -->
    <section class="section" aria-labelledby="steps-title" data-reveal>
      <h2 id="steps-title" class="section-title">이렇게 써요</h2>
      <ol class="steps">
        <li v-for="(step, index) in steps" :key="step.title" class="card step">
          <span class="pin" aria-hidden="true"><span>{{ index + 1 }}</span></span>
          <p class="step-label">Step 0{{ index + 1 }}</p>
          <h3>{{ step.title }}</h3>
          <p>{{ step.text }}</p>
        </li>
      </ol>
    </section>

    <!-- AI 남이사 -->
    <section class="section split" aria-labelledby="ai-title" data-reveal>
      <div class="split-copy">
        <p class="eyebrow"><Sparkles class="icon" aria-hidden="true" /> AI 남이사</p>
        <h2 id="ai-title" class="section-title">배치가 막막하면 남이사에게 맡겨요</h2>
        <p class="section-sub">
          화면 오른쪽 아래 남이사를 누르면 내 공간의 치수와 가구를 보고 배치를 추천해 줘요. 풍수나 채광이 궁금하면
          근거 문서와 함께 답해요.
        </p>
        <ul class="check-list">
          <li><Check class="icon" aria-hidden="true" /> 추천은 미리보기로 먼저 확인</li>
          <li><Check class="icon" aria-hidden="true" /> 허용하면 원래 페이지는 두고 새 페이지로</li>
          <li><Check class="icon" aria-hidden="true" /> MIBT 취향을 반영한 추천</li>
        </ul>
      </div>
      <div class="chat-mock" aria-label="남이사 챗봇 화면 예시">
        <div class="chat-head">
          <img :src="IMAGES.character" alt="" aria-hidden="true" />
          <strong>남이사 챗봇</strong>
        </div>
        <button v-for="action in aiActions" :key="action.label" type="button" class="chat-action" tabindex="-1">
          <span>{{ action.label }}</span>
          <small>{{ action.text }}</small>
        </button>
        <div class="chat-card">
          <p class="chat-card-title"><Sparkles class="icon" aria-hidden="true" /> AI 배치 추천</p>
          <p class="chat-card-text">허용하면 원래 페이지는 두고 이 배치로 새 페이지를 만들어요.</p>
          <div class="chat-card-buttons" aria-hidden="true">
            <span class="ghost">미리보기</span><span class="solid">새 페이지로 만들기</span>
          </div>
        </div>
      </div>
    </section>

    <!-- 함께 편집 -->
    <section class="section" aria-labelledby="together-title" data-reveal>
      <div class="together card">
        <div class="together-copy">
          <p class="eyebrow"><Users class="icon" aria-hidden="true" /> 함께 쓰기</p>
          <h2 id="together-title" class="section-title">가족과 같이 고치고, 언제든 되돌려요</h2>
          <ul class="feature-list">
            <li v-for="item in collaboration" :key="item.title">
              <component :is="item.icon" class="feature-icon" aria-hidden="true" />
              <div>
                <strong>{{ item.title }}</strong>
                <p>{{ item.text }}</p>
              </div>
            </li>
          </ul>
        </div>
        <img
          :src="IMAGES.collaboration"
          alt="함께 편집 중인 워크스페이스. 페이지 목록에 다른 참여자가 보고 있는 표시가 있다."
          width="1440"
          height="900"
          class="together-shot"
        />
      </div>
    </section>

    <!-- MIBT · 이사업체 -->
    <section class="section duo" aria-label="취향 검사와 이사업체" data-reveal>
      <article class="card mibt">
        <p class="eyebrow"><Ruler class="icon" aria-hidden="true" /> MIBT 인테리어 취향 검사</p>
        <h2 class="duo-title">내 취향부터 알고 시작해요</h2>
        <p>질문에 답하면 어울리는 스타일·소재·색상을 알려 줘요. 결과를 프로젝트에 적용하면 남이사도 그 취향으로 추천해요.</p>
        <div class="swatches" aria-hidden="true">
          <span style="background: #f4e9d7" /><span style="background: #cdb79e" /><span
            style="background: #a78c70"
          /><span style="background: #9aab90" />
        </div>
        <RouterLink :to="ROUTES.mibt" class="text-link">
          검사하러 가기 <ArrowRight class="icon" aria-hidden="true" />
        </RouterLink>
      </article>
      <article class="card card-dark partner">
        <p class="eyebrow eyebrow-light"><Truck class="icon" aria-hidden="true" /> 이사업체 연결</p>
        <h2 class="duo-title">배치도 그대로 견적을 받아요</h2>
        <ol class="flow">
          <li v-for="(item, index) in partnerFlow" :key="item">
            <span class="flow-pin">{{ index + 1 }}</span>{{ item }}
          </li>
        </ol>
        <RouterLink :to="ROUTES.partner" class="text-link text-link-light">
          업체로 참여하기 <ArrowRight class="icon" aria-hidden="true" />
        </RouterLink>
      </article>
    </section>

    <!-- 자주 묻는 질문 -->
    <section class="section faq" aria-labelledby="faq-title" data-reveal>
      <div class="faq-head">
        <h2 id="faq-title" class="section-title">자주 묻는 질문</h2>
        <div class="faq-ask">
          <p>찾는 답이 없나요?</p>
          <RouterLink to="/inquiry" class="button button-soft faq-ask-button">
            <Mail class="icon" aria-hidden="true" /> 문의하기
          </RouterLink>
        </div>
      </div>
      <div class="faq-list">
        <details v-for="item in faqs" :key="item.q" class="card faq-item">
          <summary>
            <MessageCircle class="icon" aria-hidden="true" />
            {{ item.q }}
          </summary>
          <p>{{ item.a }}</p>
        </details>
      </div>
    </section>

    <!-- 마무리 -->
    <section class="cta" aria-labelledby="cta-title" data-reveal>
      <div class="cta-inner">
        <div>
          <h2 id="cta-title" class="cta-title">지금 쓰는 소파,<br />새집에도 들어가요?</h2>
          <p class="cta-sub">치수만 넣으면 바로 확인할 수 있어요.</p>
          <RouterLink :to="ROUTES.start" class="button button-yellow">
            내 프로젝트 시작하기 <ArrowRight class="icon" aria-hidden="true" />
          </RouterLink>
        </div>
        <img :src="IMAGES.character" alt="" class="cta-character" aria-hidden="true" />
      </div>
    </section>
  </div>
</template>

<style>
/* 메인 페이지 서체. 없으면 앱 기본 서체로 보인다. */
@import url('https://cdn.jsdelivr.net/gh/orioncactus/pretendard@v1.3.9/dist/web/variable/pretendardvariable-dynamic-subset.min.css');
@import url('https://cdn.jsdelivr.net/gh/wanteddev/wanted-sans@v1.0.3/packages/wanted-sans/fonts/webfonts/variable/split/WantedSansVariable.min.css');
</style>

<style scoped>
.home {
  --home-bg: #f0f0f0;
  --deep: #173f34;
  --green: #2f7a63;
  --green-soft: #e3efe9;
  --yellow: #ffd94d;
  --ink: #111111;
  --sub: #555c59;
  --radius: 26px;
  --display: 'Wanted Sans Variable', 'Wanted Sans', 'Pretendard Variable', Pretendard, sans-serif;
  --body: 'Pretendard Variable', Pretendard, 'Spoqa Han Sans Neo', sans-serif;

  /* 앱 본문 폭(1200px)보다 넓게 쓴다. 화면 가운데에 두고 좌우 24px은 남긴다. */
  --home-width: min(1320px, calc(100vw - 48px));
  width: var(--home-width);
  margin: -1rem 0 0 calc(50% - var(--home-width) / 2);
  font-family: var(--body);
  color: var(--ink);
  word-break: keep-all;
}

.icon {
  width: 1em;
  height: 1em;
  flex-shrink: 0;
}

/* 공통 */
.section {
  margin-top: 120px;
}
.section-title {
  font-family: var(--display);
  font-weight: 800;
  font-size: 40px;
  line-height: 1.25;
  letter-spacing: -0.02em;
}
.section-sub {
  margin-top: 16px;
  font-size: 18px;
  line-height: 1.7;
  color: var(--sub);
}
.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: 15px;
  font-weight: 700;
  color: var(--green);
}
.eyebrow-light {
  color: var(--yellow);
}
.card {
  border-radius: var(--radius);
  background: #ffffff;
  padding: 32px;
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease;
}
.card:hover {
  transform: translateY(-3px);
  box-shadow: 0 14px 32px rgb(23 63 52 / 0.08);
}
.card h3 {
  margin-top: 16px;
  font-family: var(--display);
  font-weight: 800;
  font-size: 24px;
}
.card p {
  margin-top: 8px;
  line-height: 1.65;
  color: var(--sub);
}
.card-icon {
  width: 32px;
  height: 32px;
  color: var(--green);
}
.card-dark {
  background: var(--deep);
  color: #ffffff;
}
.card-dark p {
  color: rgb(255 255 255 / 0.78);
}
.card-dark .card-icon {
  color: var(--yellow);
}

.button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 56px;
  padding: 0 28px;
  border-radius: 16px;
  font-size: 17px;
  font-weight: 700;
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease;
}
.button:hover {
  transform: translateY(-2px);
}
.button-primary {
  background: var(--deep);
  color: #ffffff;
  box-shadow: 0 10px 24px rgb(23 63 52 / 0.25);
}
.button-soft {
  background: var(--green-soft);
  color: var(--deep);
}
.button-yellow {
  background: var(--yellow);
  color: var(--deep);
}

/* 히어로 */
.hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding-top: 24px;
  text-align: center;
}
.chip {
  display: inline-block;
  padding: 8px 14px;
  border-radius: 999px;
  background: #ffffff;
  font-size: 14px;
  font-weight: 700;
  color: var(--green);
}
.hero-title {
  margin-top: 24px;
  font-family: var(--display);
  font-weight: 800;
  font-size: clamp(40px, 7.4vw, 92px);
  line-height: 1.08;
  letter-spacing: -0.045em;
}
.marker {
  background: linear-gradient(transparent 60%, var(--yellow) 60%, var(--yellow) 92%, transparent 92%);
  color: inherit;
  padding: 0 4px;
}
.hero-sub {
  margin-top: 24px;
  font-size: 19px;
  line-height: 1.7;
  color: var(--sub);
}
.hero-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
  margin-top: 32px;
}
.partner-link {
  margin-top: 20px;
  font-size: 14px;
  color: var(--sub);
}
.partner-link a {
  margin-left: 4px;
  font-weight: 700;
  color: var(--green);
  text-decoration: underline;
  text-underline-offset: 3px;
}

/* 대형 무대: 어두운 판 위에 기울어진 실제 화면 */
.stage {
  position: relative;
  margin-top: 56px;
  padding: 72px 64px 120px;
  overflow: hidden;
  border-radius: 28px;
  background: var(--deep);
}
.stage-glow {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(60% 50% at 20% 10%, rgb(47 122 99 / 0.75), transparent 70%),
    radial-gradient(40% 40% at 85% 20%, rgb(255 217 77 / 0.28), transparent 70%),
    radial-gradient(70% 60% at 50% 110%, rgb(47 122 99 / 0.6), transparent 70%);
  pointer-events: none;
}
.browser {
  position: relative;
  overflow: hidden;
  max-width: 980px;
  margin: 0 auto;
  border-radius: 18px;
  background: #ffffff;
  box-shadow:
    0 40px 80px rgb(0 0 0 / 0.45),
    0 0 0 1px rgb(255 255 255 / 0.08);
  transform: perspective(1800px) rotateX(10deg) rotateZ(-2deg);
  transform-origin: center top;
  transition: transform 0.6s ease;
}
.stage.is-flat .browser {
  transform: none;
}
.browser-bar {
  display: flex;
  gap: 6px;
  padding: 12px 16px;
  background: #f7f7f7;
}
.browser-bar span {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #d9d9d9;
}
.browser img,
.card-shot,
.together-shot {
  display: block;
  width: 100%;
  height: auto;
}
.character-sticker {
  position: absolute;
  top: 36px;
  right: 9%;
  width: 96px;
  height: auto;
  object-fit: contain;
  transform: rotate(10deg);
}
.sticker {
  position: absolute;
  left: 7%;
  bottom: 140px;
  padding: 10px 16px;
  border-radius: 14px;
  background: var(--yellow);
  font-weight: 800;
  font-size: 15px;
  color: var(--deep);
  transform: rotate(-4deg);
  box-shadow: 0 8px 18px rgb(0 0 0 / 0.2);
}
.pill-bar {
  position: absolute;
  left: 50%;
  bottom: 32px;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px;
  border-radius: 18px;
  background: rgb(17 17 17 / 0.85);
  backdrop-filter: blur(10px);
  transform: translateX(-50%);
  white-space: nowrap;
}
.pill-logo {
  display: inline-flex;
  padding: 0 10px;
}
.pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 44px;
  padding: 0 14px;
  border-radius: 12px;
  background: rgb(255 255 255 / 0.08);
  font-size: 14px;
  font-weight: 600;
  color: #ffffff;
}
.pill-yellow {
  background: var(--yellow);
  font-weight: 800;
  color: var(--deep);
  transition: transform 0.2s ease;
}
.pill-yellow:hover {
  transform: translateY(-2px);
}

/* 벤토 */
.bento {
  display: grid;
  grid-template-columns: 1.6fr 1fr;
  grid-template-rows: 1fr 1fr;
  gap: 20px;
  margin-top: 40px;
}
.card-main {
  grid-row: span 2;
  display: flex;
  flex-direction: column;
  gap: 24px;
  overflow: hidden;
  padding-bottom: 0;
}
.card-main h3 {
  font-size: 30px;
}
.card-shot {
  margin-top: auto;
  border-radius: 16px 16px 0 0;
  box-shadow: 0 -4px 24px rgb(0 0 0 / 0.08);
}

/* 사용 순서 */
.steps {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
  margin-top: 40px;
  counter-reset: step;
}
.step {
  position: relative;
}
.step:nth-child(2) {
  transform: translateY(24px);
}
.step:nth-child(2):hover {
  transform: translateY(21px);
}
.pin {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 50% 50% 50% 0;
  background: var(--green);
  font-family: var(--display);
  font-weight: 800;
  color: #ffffff;
  transform: rotate(-45deg);
}
.pin > span {
  transform: rotate(45deg);
  line-height: 1;
}
.step-label {
  margin-top: 16px;
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: var(--green);
}
.step h3 {
  margin-top: 4px;
}

/* 체험하기 */
/* AI */
.split {
  display: grid;
  grid-template-columns: 1fr 1fr;
  align-items: center;
  gap: 56px;
}
.check-list {
  display: grid;
  gap: 10px;
  margin-top: 24px;
}
.check-list li {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}
.check-list .icon {
  color: var(--green);
}
.chat-mock {
  display: grid;
  gap: 12px;
  padding: 24px;
  border-radius: var(--radius);
  background: #ffffff;
  box-shadow: 0 24px 48px rgb(23 63 52 / 0.1);
}
.chat-head {
  display: flex;
  align-items: center;
  gap: 10px;
  font-family: var(--display);
  font-size: 20px;
}
.chat-head img {
  width: 40px;
  height: 40px;
  object-fit: contain;
  border-radius: 50%;
  background: var(--green-soft);
}
.chat-action {
  display: grid;
  gap: 2px;
  padding: 14px 16px;
  border: 2px solid #1d4ed8;
  border-radius: 14px;
  text-align: left;
  pointer-events: none;
}
.chat-action span {
  font-weight: 800;
  color: #1d4ed8;
}
.chat-action small {
  font-size: 13px;
  color: var(--sub);
}
.chat-card {
  padding: 16px;
  border: 1px solid var(--green-soft);
  border-radius: 14px;
}
.chat-card-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  font-weight: 800;
  color: var(--green);
}
.chat-card-text {
  margin-top: 6px;
  font-size: 13px;
  color: var(--sub);
}
.chat-card-buttons {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin-top: 12px;
  font-size: 13px;
  font-weight: 700;
  text-align: center;
}
.chat-card-buttons span {
  padding: 8px;
  border-radius: 10px;
}
.chat-card-buttons .ghost {
  border: 1px solid #d9d9d9;
}
.chat-card-buttons .solid {
  background: var(--deep);
  color: #ffffff;
}

/* 함께 편집 */
.together {
  display: grid;
  grid-template-columns: 0.9fr 1.1fr;
  align-items: center;
  gap: 40px;
  padding: 48px;
}
.together:hover {
  transform: none;
}
.feature-list {
  display: grid;
  gap: 20px;
  margin-top: 28px;
}
.feature-list li {
  display: flex;
  gap: 14px;
}
.feature-list strong {
  font-size: 17px;
}
.feature-list p {
  margin-top: 2px;
}
.feature-icon {
  width: 40px;
  height: 40px;
  flex-shrink: 0;
  padding: 9px;
  border-radius: 12px;
  background: var(--green-soft);
  color: var(--green);
}
.together-shot {
  border-radius: 16px;
  box-shadow: 0 16px 40px rgb(0 0 0 / 0.12);
}

/* MIBT · 업체 */
.duo {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  gap: 20px;
}
.duo-title {
  font-family: var(--display);
  font-weight: 800;
  font-size: 28px;
  line-height: 1.3;
}
.swatches {
  display: flex;
  gap: 8px;
  margin-top: 20px;
}
.swatches span {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  box-shadow: inset 0 0 0 1px rgb(0 0 0 / 0.06);
}
.text-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 24px;
  font-weight: 700;
  color: var(--green);
}
.text-link-light {
  color: var(--yellow);
}
.flow {
  display: grid;
  gap: 10px;
  margin-top: 20px;
}
.flow li {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 14px;
  background: rgb(255 255 255 / 0.08);
  font-weight: 600;
}
.flow-pin {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: var(--yellow);
  font-size: 13px;
  font-weight: 800;
  color: var(--deep);
}

/* FAQ */
.faq-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}
.faq-ask {
  display: flex;
  align-items: center;
  gap: 14px;
  color: var(--sub);
  font-size: 16px;
}
.faq-ask-button {
  height: 48px;
  padding: 0 22px;
  font-size: 16px;
}
.faq-list {
  display: grid;
  gap: 12px;
  margin-top: 32px;
}
.faq-item {
  padding: 22px 28px;
}
.faq-item:hover {
  transform: none;
}
.faq-item summary {
  display: flex;
  align-items: center;
  gap: 10px;
  cursor: pointer;
  font-size: 18px;
  font-weight: 700;
  list-style: none;
}
.faq-item summary::-webkit-details-marker {
  display: none;
}
.faq-item summary .icon {
  color: var(--green);
}
.faq-item p {
  margin-top: 12px;
  padding-left: 28px;
}

/* 마무리: 화면 폭 전체를 쓴다. */
.cta {
  width: 100vw;
  margin: 120px 0 -3rem calc(50% - 50vw);
  background: var(--deep);
  color: #ffffff;
}
.cta-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 32px;
  width: var(--home-width);
  margin: 0 auto;
  padding: 80px 16px;
}
.cta-title {
  font-family: var(--display);
  font-weight: 800;
  font-size: 48px;
  line-height: 1.25;
}
.cta-sub {
  margin: 16px 0 32px;
  font-size: 18px;
  color: rgb(255 255 255 / 0.78);
}
.cta-character {
  width: 220px;
  height: auto;
  object-fit: contain;
}

/* 스크롤 등장 */
[data-reveal] {
  opacity: 0;
  transform: translateY(28px);
  transition:
    opacity 0.7s ease,
    transform 0.7s ease;
}
[data-reveal].is-visible {
  opacity: 1;
  transform: none;
}

@media (prefers-reduced-motion: reduce) {
  [data-reveal],
  .card,
  .button {
    transition: none;
  }
}

@media (max-width: 820px) {
  .split,
  .together,
  .duo,
  .bento,
  .steps {
    grid-template-columns: 1fr;
  }
  .bento {
    grid-template-rows: auto;
  }
  .card-main {
    grid-row: auto;
  }
  .hero-title {
    font-size: 40px;
  }
  .hero-sub br {
    display: none;
  }
  .stage {
    padding: 32px 16px 96px;
  }
  .browser {
    transform: none;
  }
  .sticker {
    display: none;
  }
  .character-sticker {
    width: 64px;
    top: 8px;
    right: 8px;
  }
  .pill-bar .pill:not(.pill-yellow) {
    display: none;
  }
  .section {
    margin-top: 80px;
  }
  .section-title,
  .cta-title {
    font-size: 32px;
  }
  .step:nth-child(2),
  .step:nth-child(2):hover {
    transform: none;
  }
  .together {
    padding: 28px;
  }
  .cta-inner {
    flex-direction: column;
    align-items: flex-start;
    padding: 56px 16px;
  }
  .cta-character {
    width: 140px;
    align-self: flex-end;
  }
}
</style>
