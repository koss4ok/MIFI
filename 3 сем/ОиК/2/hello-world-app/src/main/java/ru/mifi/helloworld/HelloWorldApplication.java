package ru.mifi.helloworld;

import java.util.ArrayList;
import java.util.List;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class HelloWorldApplication {
    private static final Logger log = LoggerFactory.getLogger(HelloWorldApplication.class);
    private final Counter helloRequests;
    private volatile List<byte[]> retainedMemory = List.of();

    public HelloWorldApplication(MeterRegistry meterRegistry) {
        this.helloRequests = meterRegistry.counter("hello_requests");
    }

    public static void main(String[] args) {
        SpringApplication.run(HelloWorldApplication.class, args);
    }

    @GetMapping("/")
    public String hello() {
        helloRequests.increment();
        log.info("Hello World endpoint requested");
        return "Hello, World!";
    }

    @GetMapping("/memory-load")
    public String allocateMemory(@RequestParam(defaultValue = "260") int megabytes) {
        int boundedMegabytes = Math.max(1, Math.min(megabytes, 260));
        List<byte[]> allocations = new ArrayList<>();
        int remainingMegabytes = boundedMegabytes;
        while (remainingMegabytes > 0) {
            int chunkMegabytes = Math.min(8, remainingMegabytes);
            byte[] allocation = new byte[chunkMegabytes * 1024 * 1024];
            for (int i = 0; i < allocation.length; i += 4096) {
                allocation[i] = 1;
            }
            allocations.add(allocation);
            remainingMegabytes -= chunkMegabytes;
        }
        retainedMemory = allocations;
        log.warn("Retained {} MiB of heap memory for the alert test", boundedMegabytes);
        return "Allocated and retained " + boundedMegabytes + " MiB";
    }

    @GetMapping("/memory-clear")
    public String clearMemory() {
        retainedMemory = List.of();
        System.gc();
        log.info("Released test heap allocation");
        return "Released test heap allocation";
    }
}
