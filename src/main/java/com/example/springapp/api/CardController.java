package com.example.springapp.api;

import com.example.springapp.api.dto.CardResponse;
import com.example.springapp.model.Card;
import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.CardService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * The logged-in customer's debit cards. Always the caller's own: someone else's card id is answered with 404.
 * A change the card's status does not allow (e.g. freezing a lost card) is answered with 409.
 */
@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cardService;
    private final AccessGuard access;

    public CardController(CardService cardService, AccessGuard access) {
        this.cardService = cardService;
        this.access = access;
    }

    @Operation(summary = "The customer's cards", description = "Active and frozen cards first, then lost and cancelled ones.")
    @GetMapping
    public List<CardResponse> list() {
        return cardService.list(me()).stream().map(this::response).toList();
    }

    @Operation(summary = "Block an active card for now")
    @PostMapping("/{id}/freeze")
    public CardResponse freeze(@PathVariable Long id) {
        return response(cardService.freeze(me(), id));
    }

    @Operation(summary = "Make a frozen card usable again")
    @PostMapping("/{id}/unfreeze")
    public CardResponse unfreeze(@PathVariable Long id) {
        return response(cardService.unfreeze(me(), id));
    }

    @Operation(summary = "Report a card lost", description = "Blocks it for good. Cannot be undone.")
    @PostMapping("/{id}/report-lost")
    public CardResponse reportLost(@PathVariable Long id) {
        return response(cardService.reportLost(me(), id));
    }

    @Operation(summary = "Order a new card in place of a lost one",
            description = "Once per lost card, while its account is open. Returns the new card.")
    @PostMapping("/{id}/replacement")
    @ResponseStatus(HttpStatus.CREATED)
    public CardResponse orderReplacement(@PathVariable Long id) {
        return response(cardService.orderReplacement(me(), id));
    }

    private CardResponse response(Card card) {
        return CardResponse.from(card, cardService.replaced(card));
    }

    private Long me() {
        return access.currentUser().customerId();
    }
}
