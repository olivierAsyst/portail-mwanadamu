package cd.asso.portail.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Configuration du pool de threads pour @Async.
 * Utilisé par :
 *  - AnnuaireNotificationService.notifierNouvelleEntree()
 *  - UserService.envoyerEmailVerification()
 *  - UserService.envoyerEmailReset()
 *
 * Dimensionné pour un VPS 2 GB RAM — threads limités.
 */
@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig implements AsyncConfigurer {

    @Bean(name = "taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor exec = new ThreadPoolTaskExecutor();
        exec.setCorePoolSize(2);         // 2 threads toujours actifs
        exec.setMaxPoolSize(5);          // Max 5 threads simultanés
        exec.setQueueCapacity(50);       // File d'attente pour les tâches
        exec.setThreadNamePrefix("portail-async-");
        exec.setKeepAliveSeconds(60);
        exec.initialize();
        return exec;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        // Log les exceptions non attrapées dans les méthodes @Async
        return (ex, method, params) ->
            log.error("[Async] Exception non gérée dans {} : {}", method.getName(), ex.getMessage(), ex);
    }
}
