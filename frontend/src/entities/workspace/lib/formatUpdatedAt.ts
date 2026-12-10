const formatter = new Intl.DateTimeFormat('ko-KR', {
  month: 'long',
  day: 'numeric',
  hour: 'numeric',
  minute: '2-digit',
})

export const formatUpdatedAt = (iso: string) => formatter.format(new Date(iso))
