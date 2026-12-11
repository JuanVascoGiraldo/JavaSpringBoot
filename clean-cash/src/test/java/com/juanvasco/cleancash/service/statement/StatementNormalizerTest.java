package com.juanvasco.cleancash.service.statement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.juanvasco.cleancash.entity.transaction.TransactionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Statement normalization (Claude output is not trusted)")
class StatementNormalizerTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private StatementResult parse(String json) throws Exception {
        return StatementNormalizer.toResult(mapper.readTree(json));
    }

    @Test
    @DisplayName("Invalid rows are dropped; amounts become positive and rows are sorted by date")
    void movements() throws Exception {
        StatementResult result = parse("""
                {"movements":[
                  {"date":"2026-10-20","title":"Oxxo","description":"OXXO  INSURGENTES","amount":-45.678,"type":"bill","concept":0},
                  {"date":"2026-10-02","title":"Nómina","description":"NOMINA","amount":15000,"type":"income","concept":0},
                  {"date":"bad","title":"X","description":"Y","amount":1,"type":"bill","concept":0},
                  {"date":"2026-10-03","title":"Cero","description":"Cero","amount":0,"type":"bill","concept":0},
                  {"date":"2026-10-04","title":"Enorme","description":"Enorme","amount":2000000,"type":"bill","concept":0},
                  "not an object"
                ]}""");

        assertThat(result.movements()).extracting(StatementMovement::title).containsExactly("Nómina", "Oxxo");
        StatementMovement oxxo = result.movements().get(1);
        assertThat(oxxo.amount()).isEqualByComparingTo("45.68");
        assertThat(oxxo.description()).isEqualTo("OXXO INSURGENTES");
        assertThat(oxxo.type()).isEqualTo(TransactionType.BILL);
        assertThat(result.summary().detectedCredits()).isEqualByComparingTo("15000");
    }

    @Test
    @DisplayName("Unknown categories fall back to Other and short texts get a default")
    void fallbacks() throws Exception {
        StatementResult result = parse("""
                {"movements":[
                  {"date":"2026-10-01","title":"","description":"","amount":10,"type":"income","concept":99},
                  {"date":"2026-10-01","title":"Muy %s","description":"ok","amount":10,"type":"bill","concept":"3"}
                ]}""".formatted("largo ".repeat(20)));

        StatementMovement income = result.movements().get(0);
        assertThat(income.concept()).isEqualTo(7);
        assertThat(income.title()).isEqualTo("Ingreso");
        assertThat(income.description()).isEqualTo("Ingreso");
        StatementMovement bill = result.movements().get(1);
        assertThat(bill.concept()).isEqualTo(11);
        assertThat(bill.title()).hasSizeLessThanOrEqualTo(50);
        assertThat(bill.description()).isEqualTo(bill.title());
    }

    @Test
    @DisplayName("Totals match within one peso; without bank totals there is nothing to compare")
    void totals() throws Exception {
        StatementResult result = parse("""
                {"statement":{"bank":"  Nu  ","period_start":"2026-10-01","period_end":"oops",
                              "reported_charges":-100.5,"reported_credits":null},
                 "movements":[{"date":"2026-10-01","title":"Compra","description":"Compra","amount":101,"type":"bill","concept":1}]}
                """);
        StatementSummary summary = result.summary();
        assertThat(summary.bank()).isEqualTo("Nu");
        assertThat(summary.periodStart()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(summary.periodEnd()).isNull();
        assertThat(summary.reportedCharges()).isEqualByComparingTo("100.50");
        assertThat(summary.totalsMatch()).isTrue();

        StatementSummary off = new StatementSummary(null, null, null, new BigDecimal("100"), null,
                new BigDecimal("98.5"), BigDecimal.ZERO);
        assertThat(off.totalsMatch()).isFalse();
        assertThat(parse("{}").summary().totalsMatch()).isNull();
        assertThat(parse("{}").movements()).isEmpty();
    }

    @Test
    @DisplayName("The duplicate filter counts repeated movements one by one")
    void duplicates() {
        MovementKey coffee = MovementKey.of(LocalDate.of(2026, 10, 1), new BigDecimal("50"), TransactionType.BILL,
                "Starbucks  REFORMA");
        DuplicateFilter filter = new DuplicateFilter(List.of(coffee));

        MovementKey sameText = MovementKey.of(LocalDate.of(2026, 10, 1), new BigDecimal("50.00"),
                TransactionType.BILL, " starbucks reforma ");
        assertThat(sameText).isEqualTo(coffee);
        assertThat(filter.isDuplicate(sameText)).isTrue();
        // A second identical charge on the same day is new
        assertThat(filter.isDuplicate(sameText)).isFalse();
        assertThat(DuplicateFilter.empty().isDuplicate(coffee)).isFalse();
    }
}
