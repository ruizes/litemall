package org.linlinjava.litemall.core.rabbitmq;

import org.linlinjava.litemall.core.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class CouponSeckillProducer {
    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * 发送优惠券秒杀请求
     * @param userId 用户ID
     * @param couponId 优惠券ID
     */
    public void sendSeckillRequest(Integer userId, Integer couponId) {
        // 构建消息内容
        String message = userId + "," + couponId;
        // 发送消息到交换机
        rabbitTemplate.convertAndSend(RabbitMQConfig.COUPON_SECKILL_EXCHANGE,
                RabbitMQConfig.COUPON_SECKILL_ROUTING_KEY, message);
    }
}