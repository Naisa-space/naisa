import type { FurnitureKind, Size } from './types'

export interface CatalogItem extends Size {
  kind: FurnitureKind
  name: string
}

/** 기본 가구. 흔한 제품 크기로 시작하고, 추가한 뒤 실측값으로 바꾼다. */
export const FURNITURE_CATALOG: readonly CatalogItem[] = [
  { kind: 'sofa', name: '3인용 소파', width: 2200, depth: 900, height: 840 },
  { kind: 'armchair', name: '1인용 소파', width: 850, depth: 850, height: 800 },
  { kind: 'bed', name: '퀸 침대', width: 1600, depth: 2100, height: 1000 },
  { kind: 'table', name: '거실 테이블', width: 1100, depth: 600, height: 400 },
  { kind: 'dining', name: '4인용 식탁', width: 1400, depth: 800, height: 740 },
  { kind: 'desk', name: '책상', width: 1200, depth: 600, height: 730 },
  { kind: 'chair', name: '의자', width: 480, depth: 520, height: 820 },
  { kind: 'wardrobe', name: '옷장', width: 1200, depth: 600, height: 2000 },
  { kind: 'drawer', name: '서랍장', width: 800, depth: 450, height: 1000 },
  { kind: 'nightstand', name: '협탁', width: 450, depth: 400, height: 500 },
  { kind: 'vanity', name: '화장대', width: 900, depth: 450, height: 1350 },
  { kind: 'mirror', name: '전신 거울', width: 500, depth: 400, height: 1600 },
  { kind: 'hanger', name: '행거', width: 1000, depth: 450, height: 1600 },
  { kind: 'shelf', name: '책장', width: 800, depth: 300, height: 1600 },
  { kind: 'tv', name: 'TV장', width: 1600, depth: 400, height: 1250 },
  { kind: 'fridge', name: '냉장고', width: 910, depth: 920, height: 1790 },
  { kind: 'washer', name: '세탁기', width: 600, depth: 650, height: 850 },
  { kind: 'aircon', name: '스탠드 에어컨', width: 360, depth: 330, height: 1800 },
  { kind: 'shoerack', name: '신발장', width: 800, depth: 350, height: 1100 },
  { kind: 'lamp', name: '스탠드 조명', width: 400, depth: 400, height: 1550 },
  { kind: 'plant', name: '화분', width: 500, depth: 500, height: 1200 },
  { kind: 'rug', name: '러그', width: 2300, depth: 1600, height: 15 },
  { kind: 'curtain', name: '커튼', width: 2000, depth: 150, height: 2200 },
  { kind: 'box', name: '이삿짐 상자', width: 520, depth: 380, height: 340 },
]
