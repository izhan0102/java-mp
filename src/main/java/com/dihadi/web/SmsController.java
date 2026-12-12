package com.dihadi.web;

import com.dihadi.model.SmsMessage;
import com.dihadi.service.SmsGateway;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Simulated SMS gateway webhook. In production an SMS aggregator would POST
 * inbound messages here and deliver the reply text back to the handset.
 */
@RestController
@RequestMapping("/api/sms")
public class SmsController {

    public record Inbound(String phone, String text) { }

    private final SmsGateway gateway;

    public SmsController(SmsGateway gateway) {
        this.gateway = gateway;
    }

    @PostMapping
    public List<SmsMessage> receive(@RequestBody Inbound in) {
        return gateway.receive(in.phone(), in.text());
    }

    @GetMapping("/{phone}")
    public List<SmsMessage> thread(@PathVariable String phone) {
        return gateway.thread(phone);
    }
}
