package com.Reco.backend.chat.provider;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic provider used in development, evidence runs and every test.
 * It recognises a small set of intents and emits the same tool calls a real
 * model would emit, so the action pipeline can be verified without a network.
 */
@Component
public class MockChatProvider implements ChatProvider {

    private static final Pattern ID = Pattern.compile("(?:#|order\\s+|product\\s+|id\\s+)(\\d+)");
    private static final Pattern QUANTITY =
            Pattern.compile("(?:quantity|qty|buy|get|add)\\s+(\\d+)|(\\d+)\\s*(?:x|×|units?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern MAX_PRICE =
            Pattern.compile("(?:under|below|less than|up to|at most)\\s*(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern MIN_PRICE =
            Pattern.compile("(?:above|over|more than|greater than|at least)\\s*(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXACT_PRICE =
            Pattern.compile("(?:with|at|for|priced at|price of)\\s*(\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);

    private static final Set<String> STOP_WORDS = Set.of(
            "add", "added", "remove", "cart", "to", "my", "the", "please", "order", "orders",
            "place", "checkout", "cancel", "notify", "me", "when", "in", "stock", "product",
            "products", "show", "find", "for", "under", "below", "with", "of", "some", "a",
            "an", "is", "are", "do", "you", "have", "get", "buy", "give", "list", "what",
            "which", "id", "quantity", "qty", "units", "unit", "x", "something", "anything",
            "any", "available", "cheap", "looking", "recommend", "suggest", "above", "over",
            "more", "than", "greater", "at", "least", "up", "most", "priced", "price");

    @Override
    public ProviderReply respond(String systemPrompt, String userMessage, List<ToolDefinition> tools) {
        String text = userMessage == null ? "" : userMessage.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        Map<String, Object> args = new LinkedHashMap<>();

        if (lower.contains("cancel") && lower.contains("order")) {
            Long orderId = extractId(text);
            if (orderId != null) {
                args.put("orderId", orderId);
            }
            return ProviderReply.tool("cancel_order", args);
        }
        if (lower.contains("wait") || lower.contains("notify")) {
            putReference(args, text);
            return ProviderReply.tool("join_waitlist", args);
        }
        if (lower.contains("place order") || lower.contains("checkout") || lower.contains("buy now")) {
            return ProviderReply.tool("create_order", args);
        }
        if (lower.contains("remove")) {
            putReference(args, text);
            return ProviderReply.tool("remove_from_cart", args);
        }
        if (lower.contains("add")) {
            putReference(args, text);
            args.put("quantity", extractQuantity(text));
            return ProviderReply.tool("add_to_cart", args);
        }
        if (lower.contains("my orders") || lower.contains("orders")) {
            return ProviderReply.tool("get_my_orders", args);
        }

        args.put("query", extractQuery(text));
        Matcher price = MAX_PRICE.matcher(text);
        if (price.find()) {
            args.put("maxPrice", Double.parseDouble(price.group(1)));
        }
        price = MIN_PRICE.matcher(text);
        if (price.find()) {
            args.put("minPrice", Double.parseDouble(price.group(1)));
        }
        price = EXACT_PRICE.matcher(text);
        if (price.find()) {
            args.put("exactPrice", Double.parseDouble(price.group(1)));
        }
        return ProviderReply.tool("search_products", args);
    }

    private static void putReference(Map<String, Object> args, String text) {
        Long id = extractId(text);
        if (id != null) {
            args.put("productId", id);
        } else {
            args.put("query", extractQuery(text));
        }
    }

    private static Long extractId(String text) {
        Matcher matcher = ID.matcher(text);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : null;
    }

    private static int extractQuantity(String text) {
        Matcher matcher = QUANTITY.matcher(text);
        if (!matcher.find()) {
            return 1;
        }
        String value = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        try {
            return Math.max(1, Integer.parseInt(value));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static String extractQuery(String text) {
        String query = Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-zA-Z0-9]+"))
                .filter(word -> word.length() > 1 && !word.matches("\\d+(?:\\.\\d+)?") && !STOP_WORDS.contains(word))
                .reduce((a, b) -> a + " " + b)
                .orElse("");
        return query.isEmpty() ? text : query;
    }
}
