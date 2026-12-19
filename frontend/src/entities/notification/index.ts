export { streamNotifications } from './api/notificationStream'
export { useNotificationStore } from './model/notificationStore'
export type {
  NotificationScreen,
  NotificationSlice,
  NotificationTarget,
  NotificationType,
  ServiceNotification,
} from './model/types'
export { default as NotificationItem } from './ui/NotificationItem.vue'
