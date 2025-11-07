package org.linlinjava.litemall.core.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    // 优惠券秒杀交换机
    public static final String COUPON_SECKILL_EXCHANGE = "coupon.seckill.exchange";
    // 优惠券秒杀队列
    public static final String COUPON_SECKILL_QUEUE = "coupon.seckill.queue";
    // 优惠券秒杀路由键
    public static final String COUPON_SECKILL_ROUTING_KEY = "coupon.seckill.routing.key";
    // 优惠券秒杀死信交换机
    public static final String COUPON_SECKILL_DLX_EXCHANGE = "coupon.seckill.dlx.exchange";
    // 优惠券秒杀死信队列
    public static final String COUPON_SECKILL_DLX_QUEUE = "coupon.seckill.dlx.queue";
    // 优惠券秒杀死信路由键
    public static final String COUPON_SECKILL_DLX_ROUTING_KEY = "coupon.seckill.dlx.routing.key";

    // 声明交换机
    @Bean
    public DirectExchange couponSeckillExchange() {
        return new DirectExchange(COUPON_SECKILL_EXCHANGE);
    }

    // 声明死信交换机
    @Bean
    public DirectExchange couponSeckillDLXExchange() {
        return new DirectExchange(COUPON_SECKILL_DLX_EXCHANGE);
    }

    // 声明死信队列
    @Bean
    public Queue couponSeckillDLXQueue() {
        return QueueBuilder.durable(COUPON_SECKILL_DLX_QUEUE).build();
    }

    // 声明优惠券秒杀队列，并绑定死信交换机
    @Bean
    public Queue couponSeckillQueue() {
        return QueueBuilder.durable(COUPON_SECKILL_QUEUE)
                .withArgument("x-dead-letter-exchange", COUPON_SECKILL_DLX_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", COUPON_SECKILL_DLX_ROUTING_KEY)
                .withArgument("x-message-ttl", 60000) // 消息过期时间 60 秒
                .build();
    }

    // 绑定优惠券秒杀队列到交换机
    @Bean
    public Binding couponSeckillBinding() {
        return BindingBuilder.bind(couponSeckillQueue())
                .to(couponSeckillExchange())
                .with(COUPON_SECKILL_ROUTING_KEY);
    }

    // 绑定死信队列到死信交换机
    @Bean
    public Binding couponSeckillDLXBinding() {
        return BindingBuilder.bind(couponSeckillDLXQueue())
                .to(couponSeckillDLXExchange())
                .with(COUPON_SECKILL_DLX_ROUTING_KEY);
    }
}