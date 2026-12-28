package com.jianai.appointment.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppointmentMappingTest {

    @Test
    void appointmentLockFlushesPreLockReadsIncludingPaymentState() {
        var configuration = new MybatisConfiguration();
        configuration.addMapper(AppointmentMapper.class);
        var statement = configuration.getMappedStatement(
                AppointmentMapper.class.getName() + ".selectByIdForUpdate");

        assertTrue(statement.isFlushCacheRequired());
        assertFalse(statement.isUseCache());
    }

    @Test
    void generatedIdUsesAppointmentPrimaryKeyAndPriceRemainsWritable() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "appointment-mapping-test");
        var info = TableInfoHelper.initTableInfo(builder, AppointmentPO.class);

        assertEquals("id", info.getKeyProperty());
        assertEquals("id", info.getKeyColumn());
        assertEquals(IdType.AUTO, info.getIdType());
        assertTrue(info.getFieldList().stream()
                .anyMatch(field -> field.getProperty().equals("originalAmount")
                        && field.getColumn().equals("original_amount")));
    }
}
