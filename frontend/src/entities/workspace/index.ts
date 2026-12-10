export { fetchFloorPlanImage, saveFloorPlanImage } from './api/floorPlanImages'
export {
  createSharedWorkspace,
  fetchSharedWorkspace,
  fetchSharedWorkspaces,
  isSharedId,
  renameSharedWorkspace,
  type SharedWorkspace,
  type WorkspaceRole,
} from './api/sharedWorkspaceApi'
export type { Participant } from './api/workspaceSocket'
export { formatUpdatedAt } from './lib/formatUpdatedAt'
export { furnitureImage } from './lib/furnitureImage'
export {
  doorAreas,
  findPlacementIssues,
  findRoomAt,
  footprint,
  formatNumber,
  formatSize,
  keepInRoom,
  type PlacementIssue,
  planBounds,
  type Rect,
  snapPosition,
  WALL_THICKNESS,
} from './lib/geometry'
export { appendOperations, applyOperations, diffPages, type EditOperation } from './lib/operations'
export { type CatalogItem, FURNITURE_CATALOG } from './model/catalog'
export { coverPage, createPage, nextPageName, PAGE_NAME_MAX } from './model/page'
export { createSamplePlan } from './model/sample'
export { type ConnectionState, createSyncSession, type SyncSession } from './model/syncSession'
export * from './model/types'
export { useVersionStore } from './model/versionStore'
export { type Wallpaper, wallpaperOf, WALLPAPERS } from './model/wallpaper'
export { useWorkspaceStore } from './model/workspaceStore'
export { default as ParticipantAvatar } from './ui/ParticipantAvatar.vue'
export { default as WorkspaceSnapshot } from './ui/WorkspaceSnapshot.vue'
