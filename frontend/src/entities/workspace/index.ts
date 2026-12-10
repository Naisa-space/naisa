export { fetchFloorPlanImage, saveFloorPlanImage } from './api/floorPlanImages'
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
export { type CatalogItem, FURNITURE_CATALOG } from './model/catalog'
export { createSamplePlan } from './model/sample'
export * from './model/types'
export { useWorkspaceStore } from './model/workspaceStore'
export { default as WorkspaceSnapshot } from './ui/WorkspaceSnapshot.vue'
