package com.campusmarket.config;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.campusmarket.service.OrderService;

/**
 * 订单超时取消与自动确认的定时入口。实际的锁、状态检查和积分结算都在事务服务中完成。
 */
@Component
public class OrderMaintenanceScheduler {

    private final OrderService orderService;

    public OrderMaintenanceScheduler(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(
            initialDelayString = "${app.order.maintenance-initial-delay-ms:60000}",
            fixedDelayString = "${app.order.maintenance-fixed-delay-ms:60000}")
    public void runMaintenance() {
        orderService.expireUnpaidOrders();
        orderService.autoConfirmDeliveredOrders();
    }
}
