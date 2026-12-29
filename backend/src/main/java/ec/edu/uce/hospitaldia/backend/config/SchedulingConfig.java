package ec.edu.uce.hospitaldia.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on the scheduled jobs, such as the expiration of unpaid holds (DP-237). */
@Configuration
@EnableScheduling
public class SchedulingConfig {}
