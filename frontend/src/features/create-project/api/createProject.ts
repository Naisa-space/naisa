import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'

import type { Project } from '@/entities/project'

export interface CreateProjectInput {
  name: string
  moveDate?: string | null
  address?: string | null
  createKey: string
}

export async function createProject(input: CreateProjectInput): Promise<Project> {
  const token = await getCsrfToken()
  const response = await apiClient.post<ApiSuccessResponse<Project>>('/projects', input, {
    headers: { 'X-XSRF-TOKEN': token },
  })
  return response.data.data
}
