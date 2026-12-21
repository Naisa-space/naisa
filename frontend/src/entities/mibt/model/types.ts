export type MibtMode = 'QUICK' | 'DETAILED'

export interface MibtOption {
  id: string
  label: string
  displayOrder: number
  imageUrl: string | null
  imageAlt: string | null
}

export interface MibtQuestion {
  id: string
  text: string
  displayMode: 'TEXT' | 'IMAGE'
  displayOrder: number
  options: MibtOption[]
}

export interface MibtQuestionSet {
  mode: MibtMode
  version: string
  testVersion: number
  totalCount: number
  questions: MibtQuestion[]
}

export interface MibtRecommendation {
  id: string
  name: string
  description: string
  style: string
  keywords: string[]
  colors: string[]
  imageUrl: string
  materials: string[]
}

export interface MibtResult {
  id: number
  mode: MibtMode
  resultType: string | null
  tiedTypes: string[]
  nearbyTypes: string[]
  questionVersion: string
  scoringVersion: string
  completedAt: string
  recommendation: MibtRecommendation | null
  testVersion: number
  typeVersion: string
  preference: {
    primaryTypes: MibtRecommendation[]
    secondaryTypes: MibtRecommendation[]
    scores: Record<string, number>
    types: MibtRecommendation[]
  }
}

export interface MibtAnswer {
  questionId: string
  optionId: string
}
