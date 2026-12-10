package com.Reco.backend.chat.tool;

import com.Reco.backend.dto.response.WaitingListEntryResponse;
import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.service.WaitingListService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class JoinWaitlistTool implements ChatTool {

    private final WaitingListService waitingListService;
    private final ProductResolver productResolver;

    @Override
    public String name() {
        return "join_waitlist";
    }

    @Override
    public String description() {
        return "Join the waiting list for a sold-out product. Uses the existing MR-21 checks.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of(
                "productId", Map.of("type", "integer", "description", "Product id"),
                "query", Map.of("type", "string", "description", "Product name when no id is given")));
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public ToolResult execute(Map<String, Object> args, User user) {
        Product product = productResolver.resolve(args);
        WaitingListEntryResponse entry = waitingListService.join(product.getId());
        return ToolResult.write(
                "Join the waiting list for " + product.getName(),
                "You are on the waiting list for " + product.getName()
                        + ". We will notify you when it is back in stock.",
                "product", product.getId());
    }
}
