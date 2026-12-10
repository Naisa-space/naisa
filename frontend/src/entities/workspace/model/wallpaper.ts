/** 벽지 색. token은 @naisa/ui의 색 토큰 이름이다. */
export const WALLPAPERS = [
  { id: 'ivory', label: '아이보리', token: 'wall-ivory' },
  { id: 'white', label: '화이트', token: 'white' },
  { id: 'gray', label: '그레이', token: 'gray300' },
  { id: 'sand', label: '샌드', token: 'wall-sand' },
  { id: 'blush', label: '블러시', token: 'wall-blush' },
  { id: 'sky', label: '스카이', token: 'wall-sky' },
  { id: 'lily', label: '릴리 그린', token: 'greenlily' },
  { id: 'aloe', label: '알로에', token: 'aloewash' },
] as const

export type Wallpaper = (typeof WALLPAPERS)[number]['id']

export const wallpaperOf = (id: Wallpaper) =>
  WALLPAPERS.find((wallpaper) => wallpaper.id === id) ?? WALLPAPERS[0]
