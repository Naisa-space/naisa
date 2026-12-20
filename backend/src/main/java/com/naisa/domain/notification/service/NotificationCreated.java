package com.naisa.domain.notification.service;

/** 새 알림을 저장했다. 커밋한 뒤 접속 중인 수신자에게 보낸다. */
record NotificationCreated(Long recipientId, NotificationView notification) {
}
