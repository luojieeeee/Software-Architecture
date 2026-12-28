package com.jianai.queue.controller.messaging;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Acknowledges check-in events already sent before synchronous check-in was introduced. */
@Component
public class QueueCheckedInListener {
    @RabbitListener(queues = QueueTopology.QUEUE_CHECKIN)
    public void acknowledgeLegacyCheckIn(Channel channel,
                                         @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        channel.basicAck(deliveryTag, false);
    }
}
