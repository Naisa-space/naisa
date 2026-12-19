import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type {
  QuoteDraftInput,
  QuoteInventory,
  QuoteLayout,
  QuoteRequest,
  QuoteRequestSummary,
  QuoteTargets,
} from '../model/types'

const base = (projectId: number) => `/projects/${projectId}/quote-requests`
const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })
const get = async <T>(url: string) => (await apiClient.get<ApiSuccessResponse<T>>(url)).data.data

export const fetchQuoteRequests = (projectId: number) => get<QuoteRequestSummary[]>(base(projectId))
/** 이어서 작성할 작성 중 요청. 없으면 null */
export const fetchQuoteDraft = (projectId: number) => get<QuoteRequest | null>(`${base(projectId)}/draft`)
export const fetchQuoteRequest = (projectId: number, id: number) => get<QuoteRequest>(`${base(projectId)}/${id}`)
export const fetchQuoteInventory = (projectId: number, id: number) =>
  get<QuoteInventory | null>(`${base(projectId)}/${id}/inventory`)
export const fetchQuoteLayout = (projectId: number, id: number) =>
  get<QuoteLayout | null>(`${base(projectId)}/${id}/layout`)
export const fetchQuoteTargets = (projectId: number, id: number) =>
  get<QuoteTargets>(`${base(projectId)}/${id}/targets`)

async function post<T>(url: string, body: unknown): Promise<T> {
  return (await apiClient.post<ApiSuccessResponse<T>>(url, body, await csrf())).data.data
}

/** 같은 createKey로 다시 보내면 처음 만든 요청을, 작성 중 요청이 있으면 그것을 돌려준다. */
export const startQuoteRequest = (projectId: number, createKey: string) =>
  post<QuoteRequest>(base(projectId), { createKey })

export async function saveQuoteDraft(projectId: number, id: number, input: QuoteDraftInput): Promise<QuoteRequest> {
  return (await apiClient.put<ApiSuccessResponse<QuoteRequest>>(`${base(projectId)}/${id}`, input, await csrf())).data.data
}

/** 이미 게시됐으면 서버가 그대로 돌려준다. */
export const publishQuoteRequest = (projectId: number, id: number) =>
  post<QuoteRequest>(`${base(projectId)}/${id}/publish`, null)
export const cancelQuoteRequest = (projectId: number, id: number, reason?: string) =>
  post<QuoteRequest>(`${base(projectId)}/${id}/cancel`, { reason: reason ?? null })
export const reRequestQuote = (projectId: number, id: number, createKey: string) =>
  post<QuoteRequest>(`${base(projectId)}/${id}/re-request`, { createKey })
