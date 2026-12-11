import { apiClient, type ApiSuccessResponse } from '@/shared/api'

import type { Project, ProjectPage } from '../model/types'

export async function fetchProjects(page = 0, size = 20): Promise<ProjectPage> {
  const response = await apiClient.get<ApiSuccessResponse<ProjectPage>>('/projects', {
    params: { page, size },
  })
  return response.data.data
}

export async function fetchProject(id: number): Promise<Project> {
  const response = await apiClient.get<ApiSuccessResponse<Project>>(`/projects/${id}`)
  return response.data.data
}
