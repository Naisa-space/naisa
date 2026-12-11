import type { Project } from '@/entities/project'
import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'

export async function updateProject(id: number, input: { name: string; moveDate: string | null; address: string | null }): Promise<Project> {
  const token = await getCsrfToken()
  const response = await apiClient.put<ApiSuccessResponse<Project>>(`/projects/${id}`, input, {
    headers: { 'X-XSRF-TOKEN': token },
  })
  return response.data.data
}

export async function deleteProject(id: number): Promise<void> {
  const token = await getCsrfToken()
  await apiClient.delete(`/projects/${id}`, { headers: { 'X-XSRF-TOKEN': token } })
}
