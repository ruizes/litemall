package org.linlinjava.litemall.wx.listener;

import org.linlinjava.litemall.core.config.RabbitMQConfig;
import org.linlinjava.litemall.core.redis.RedisService;
import org.linlinjava.litemall.db.domain.LitemallCoupon;
import org.linlinjava.litemall.db.domain.LitemallCouponUser;
import org.linlinjava.litemall.db.service.LitemallCouponService;
import org.linlinjava.litemall.db.service.LitemallCouponUserService;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Component
public class CouponSeckillConsumer {
    private static final Logger logger = LoggerFactory.getLogger(CouponSeckillConsumer.class);

    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private RedisService redisService;
    @Autowired
    private LitemallCouponService couponService;
    @Autowired
    private LitemallCouponUserService couponUserService;

    // 优惠券库存Redis键前缀
    private static final String COUPON_STOCK_PREFIX = "coupon:stock:";
    // 用户已领取优惠券Redis键前缀
    private static final String USER_COUPON_PREFIX = "user:coupon:";

    @RabbitListener(queues = RabbitMQConfig.COUPON_SECKILL_QUEUE)
    public void processSeckillRequest(String message) {
        try {
            logger.info("处理优惠券秒杀请求: {}", message);
            // 解析消息
            String[] parts = message.split(",");
            Integer userId = Integer.parseInt(parts[0]);
            Integer couponId = Integer.parseInt(parts[1]);

            // 1. Redis预校验
            // 检查用户是否已领取
            String userCouponKey = USER_COUPON_PREFIX + userId + ":" + couponId;
            if (redisService.exists(userCouponKey)) {
                logger.info("用户已领取过该优惠券: userId={}, couponId={}", userId, couponId);
                return;
            }

            // 检查库存
            String stockKey = COUPON_STOCK_PREFIX + couponId;
            Integer stock = redisService.get(stockKey);
            if (stock == null || stock <= 0) {
                logger.info("优惠券库存不足: couponId={}", couponId);
                return;
            }

            // 2. 加Redisson公平锁
            String lockKey = "coupon:seckill:lock:" + couponId;
            RLock lock = redissonClient.getFairLock(lockKey);
            // 尝试加锁，等待时间30秒，锁自动释放时间60秒
            boolean isLocked = lock.tryLock(30, 60, TimeUnit.SECONDS);
            if (!isLocked) {
                logger.info("获取锁失败: couponId={}", couponId);
                return;
            }

            try {
                // 3. 数据库校验
                // 再次检查库存
                LitemallCoupon coupon = couponService.findById(couponId);
                if (coupon == null) {
                    logger.info("优惠券不存在: couponId={}", couponId);
                    return;
                }

                // 检查优惠券状态
                if (coupon.getStatus() != 0) {
                    logger.info("优惠券不可用: couponId={}", couponId);
                    return;
                }

                // 检查优惠券有效期
                LocalDateTime now = LocalDateTime.now();
                if (now.isBefore(coupon.getStartTime()) || now.isAfter(coupon.getEndTime())) {
                    logger.info("优惠券不在有效期内: couponId={}", couponId);
                    return;
                }

                // 检查用户已领取数量
                Integer userCouponCount = couponUserService.countUserAndCoupon(userId, couponId);
                if (userCouponCount >= coupon.getLimit()) {
                    logger.info("用户已达到领取上限: userId={}, couponId={}", userId, couponId);
                    // 将用户已领取信息存入Redis
                    redisService.set(userCouponKey, "1");
                    return;
                }

                // 4. 扣减库存
                // 扣减Redis库存
                redisService.decr(stockKey);

                // 5. 生成优惠券领取记录
                LitemallCouponUser couponUser = new LitemallCouponUser();
                couponUser.setCouponId(couponId);
                couponUser.setUserId(userId);
                couponUser.setStartTime(coupon.getStartTime());
                couponUser.setEndTime(coupon.getEndTime());
                couponUserService.add(couponUser);

                logger.info("优惠券领取成功: userId={}, couponId={}", userId, couponId);
            } finally {
                // 释放锁
                lock.unlock();
            }
        } catch (Exception e) {
            logger.error("处理优惠券秒杀请求失败: {}", message, e);
            // 可以考虑将失败消息重新放入队列或记录到数据库
        }
    }
}