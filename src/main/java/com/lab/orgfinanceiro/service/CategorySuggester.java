package com.lab.orgfinanceiro.service;

import com.lab.orgfinanceiro.domain.Category;
import com.lab.orgfinanceiro.domain.VariableExpense;
import com.lab.orgfinanceiro.repository.CategoryRepository;
import com.lab.orgfinanceiro.repository.VariableExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Sugere a categoria de uma compra importada.
 * 1) HISTORY: a categoria que você já deu ao mesmo estabelecimento (mais recente primeiro).
 * 2) KEYWORD: palavras comuns, só se existir uma categoria com o nome indicado.
 */
@Service
public class CategorySuggester {

    public record Suggestion(Category category, String source) {}

    private record KeywordRule(String categoryName, List<String> keywords) {}

    private static final List<KeywordRule> RULES = List.of(
            new KeywordRule("Transporte", List.of("uber", "99", "cabify", "posto", "shell", "ipiranga", "estacionamento")),
            new KeywordRule("Alimentação", List.of("ifood", "rappi", "supermercado", "padaria", "restaurante", "lanchonete", "atacadao", "assai")),
            new KeywordRule("Assinaturas", List.of("netflix", "spotify", "disney", "youtube", "hbo", "globoplay", "prime")),
            new KeywordRule("Saúde", List.of("farmacia", "drogaria", "drogasil", "raia")));

    private final VariableExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;

    public CategorySuggester(VariableExpenseRepository expenseRepository, CategoryRepository categoryRepository) {
        this.expenseRepository = expenseRepository;
        this.categoryRepository = categoryRepository;
    }

    /** Carrega histórico e categorias uma vez e devolve a função de consulta por descrição. */
    @Transactional(readOnly = true)
    public Function<String, Optional<Suggestion>> buildLookup() {
        Map<String, Category> history = new HashMap<>();
        for (VariableExpense expense : expenseRepository.findCategorizedNewestFirst()) {
            history.putIfAbsent(ImportText.merchantKey(expense.getDescription()), expense.getCategory());
        }
        Map<String, Category> byName = new HashMap<>();
        categoryRepository.findAll().forEach(c -> byName.put(ImportText.fold(c.getName()), c));

        return description -> {
            String key = ImportText.merchantKey(description);
            Category known = history.get(key);
            if (known != null) {
                return Optional.of(new Suggestion(known, "HISTORY"));
            }
            return byKeyword(key, byName);
        };
    }

    private Optional<Suggestion> byKeyword(String merchantKey, Map<String, Category> byName) {
        String padded = " " + merchantKey + " ";
        for (KeywordRule rule : RULES) {
            Category category = byName.get(ImportText.fold(rule.categoryName()));
            if (category == null) continue;
            for (String keyword : rule.keywords()) {
                if (padded.contains(" " + keyword + " ")) {
                    return Optional.of(new Suggestion(category, "KEYWORD"));
                }
            }
        }
        return Optional.empty();
    }
}
