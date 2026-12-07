package com.sg.farmacia.maintenance;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Activa los cron jobs. Se puede apagar con {@code app.mantenimiento.habilitado=false}
 * (lo hacen las pruebas, y conviene si se despliegan varias réplicas y solo una debe ejecutar jobs).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.mantenimiento.habilitado", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
