<script lang="ts">
import { defineComponent, h } from 'vue'

import { renderChatMarkdown } from '../lib/chatMarkdown'

export default defineComponent({
  props: { content: { type: String, required: true } },
  setup: (props) => () => h('div', { class: 'chat-markdown' }, renderChatMarkdown(props.content)),
})
</script>

<style scoped>
.chat-markdown {
  min-width: 0;
  max-width: 100%;
  white-space: normal;
  overflow-wrap: anywhere;
  line-height: 1.65;
}

.chat-markdown :deep(p),
.chat-markdown :deep(ul),
.chat-markdown :deep(ol),
.chat-markdown :deep(blockquote),
.chat-markdown :deep(pre),
.chat-markdown :deep(table),
.chat-markdown :deep(hr) {
  margin-block: 0.75em;
}

.chat-markdown :deep(h1),
.chat-markdown :deep(h2),
.chat-markdown :deep(h3),
.chat-markdown :deep(h4),
.chat-markdown :deep(h5),
.chat-markdown :deep(h6) {
  margin-block: 1em 0.5em;
  font-weight: 700;
  line-height: 1.4;
}

.chat-markdown :deep(h1) {
  font-size: 1.3em;
}
.chat-markdown :deep(h2) {
  font-size: 1.2em;
}
.chat-markdown :deep(h3) {
  font-size: 1.1em;
}
.chat-markdown :deep(strong) {
  font-weight: 700;
}
.chat-markdown :deep(em) {
  font-style: italic;
}
.chat-markdown :deep(ul) {
  list-style: disc;
  padding-left: 1.5em;
}
.chat-markdown :deep(ol) {
  list-style: decimal;
  padding-left: 1.5em;
}
.chat-markdown :deep(li + li) {
  margin-top: 0.25em;
}
.chat-markdown :deep(li > ul),
.chat-markdown :deep(li > ol) {
  margin-block: 0.25em;
}

.chat-markdown :deep(blockquote) {
  border-left: 3px solid var(--color-gray300);
  padding-left: 0.75em;
  color: var(--color-gray700);
}

.chat-markdown :deep(a) {
  color: var(--color-evergreen);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.chat-markdown :deep(code) {
  border-radius: 4px;
  background: var(--color-gray200);
  padding: 0.1em 0.3em;
  font-family: monospace;
  font-size: 0.9em;
}

.chat-markdown :deep(pre) {
  max-width: 100%;
  overflow-x: auto;
  border-radius: 6px;
  background: var(--color-gray200);
  padding: 0.75em;
  white-space: pre;
  overflow-wrap: normal;
}

.chat-markdown :deep(pre code) {
  padding: 0;
}
.chat-markdown :deep(table) {
  display: block;
  max-width: 100%;
  overflow-x: auto;
}
.chat-markdown :deep(th),
.chat-markdown :deep(td) {
  border: 1px solid var(--color-gray300);
  padding: 0.25em 0.5em;
}
.chat-markdown :deep(> :first-child) {
  margin-top: 0;
}
.chat-markdown :deep(> :last-child) {
  margin-bottom: 0;
}
</style>
