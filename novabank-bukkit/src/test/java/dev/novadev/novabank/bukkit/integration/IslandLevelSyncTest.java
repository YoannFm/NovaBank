package dev.novadev.novabank.bukkit.integration;

import static org.assertj.core.api.Assertions.assertThat;

import dev.novadev.novabank.api.BankId;
import dev.novadev.novabank.api.BankInfo;
import dev.novadev.novabank.api.entity.EntityRef;
import dev.novadev.novabank.api.valuation.ValuationMode;
import dev.novadev.novabank.config.model.IslandLevelSettings;
import dev.novadev.novabank.api.item.ItemKey;
import dev.novadev.novabank.config.model.IslandLevelSettings.Source;
import dev.novadev.novabank.config.model.IslandLevelSettings.Target;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class IslandLevelSyncTest {

    private static final EntityRef ISLAND = new EntityRef(EntityRef.ISLAND, "6f9619ff-8b86-d011-b42d-00c04fc964ff");

    /** Bonus de valeur suivi par les champs ; le bonus de niveau a les siens. */
    private static final class FakeIsland implements IslandLevelSync.IslandBonus {

        BigDecimal bonus = new BigDecimal("500");
        BigDecimal applied = BigDecimal.ZERO;
        BigDecimal levelBonus = BigDecimal.ZERO;
        BigDecimal levelApplied = BigDecimal.ZERO;
        int writes;

        @Override
        public BigDecimal applied(Target target) {
            return target == Target.WORTH ? applied : levelApplied;
        }

        @Override
        public BigDecimal bonus(Target target) {
            return target == Target.WORTH ? bonus : levelBonus;
        }

        @Override
        public void update(Target target, BigDecimal newBonus, BigDecimal newApplied) {
            if (target == Target.WORTH) {
                bonus = newBonus;
                applied = newApplied;
            } else {
                levelBonus = newBonus;
                levelApplied = newApplied;
            }
            writes++;
        }
    }

    private final FakeIsland island = new FakeIsland();
    private BigDecimal bankValue = new BigDecimal("100");
    private Map<ItemKey, Long> stock = Map.of();
    private IslandLevelSettings settings = new IslandLevelSettings(true, Source.NOVABANK, Target.WORTH, BigDecimal.ONE);

    private final IslandLevelSync sync = new IslandLevelSync(() -> settings,
            bank -> CompletableFuture.completedFuture(Optional.of(new BankInfo(bank, ISLAND, ValuationMode.DERIVED,
                    bankValue, stock, 1))),
            id -> id.equals(ISLAND.id()) ? Optional.of(island) : Optional.empty(),
            (item, target) -> item.equals(ItemKey.minecraft("diamond_block"))
                    ? new BigDecimal(target == Target.WORTH ? "300" : "2") : BigDecimal.ZERO,
            Runnable::run,
            Logger.getLogger("test"));

    @Test
    void la_valeur_de_la_banque_s_ajoute_sans_toucher_au_bonus_existant_et_se_resynchronise() {
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());
        assertThat(island.bonus).isEqualByComparingTo("600");
        assertThat(island.applied).isEqualByComparingTo("100");

        bankValue = new BigDecimal("250");
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());
        assertThat(island.bonus).isEqualByComparingTo("750");

        bankValue = BigDecimal.ZERO;
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());
        assertThat(island.bonus).isEqualByComparingTo("500");
    }

    @Test
    void sans_changement_rien_n_est_ecrit_et_le_coefficient_s_applique() {
        settings = new IslandLevelSettings(true, Source.NOVABANK, Target.LEVEL, new BigDecimal("0.5"));
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());

        assertThat(island.writes).isEqualTo(1);
        assertThat(island.levelBonus).isEqualByComparingTo("50");
        assertThat(island.bonus).isEqualByComparingTo("500");
    }

    @Test
    void changer_apply_to_retire_la_part_de_novabank_de_l_ancien_bonus() {
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());
        assertThat(island.bonus).isEqualByComparingTo("600");

        settings = new IslandLevelSettings(true, Source.NOVABANK, Target.LEVEL, BigDecimal.ONE);
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());

        assertThat(island.bonus).isEqualByComparingTo("500");
        assertThat(island.applied).isZero();
        assertThat(island.levelBonus).isEqualByComparingTo("100");
    }

    @Test
    void desactive_ou_ile_inconnue_rien_ne_change() {
        settings = new IslandLevelSettings(false, Source.NOVABANK, Target.WORTH, BigDecimal.ONE);
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());
        assertThat(island.writes).isZero();

        settings = new IslandLevelSettings(true, Source.NOVABANK, Target.WORTH, BigDecimal.ONE);
        sync.sync(BankId.forOwner(ISLAND), "autre-ile");
        assertThat(island.writes).isZero();
    }

    @Test
    void mode_blocs_chaque_bloc_compte_dans_les_deux_bonus_avec_les_valeurs_de_l_hote() {
        settings = new IslandLevelSettings(true, Source.BLOCKS, Target.WORTH, new BigDecimal("0.5"));
        stock = Map.of(ItemKey.minecraft("diamond_block"), 10L, ItemKey.minecraft("dirt"), 64L);

        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());

        // 10 x 300 x 0,5 ; la terre ne vaut rien dans l'hote ; la valeur NovaBank (100) est ignoree.
        assertThat(island.bonus).isEqualByComparingTo("2000");
        assertThat(island.applied).isEqualByComparingTo("1500");
        assertThat(island.levelBonus).isEqualByComparingTo("10");
        assertThat(island.levelApplied).isEqualByComparingTo("10");

        settings = new IslandLevelSettings(true, Source.NOVABANK, Target.WORTH, BigDecimal.ONE);
        sync.sync(BankId.forOwner(ISLAND), ISLAND.id());

        // Retour au prix NovaBank : la part de niveau des blocs est retiree, le bonus de valeur recalcule.
        assertThat(island.bonus).isEqualByComparingTo("600");
        assertThat(island.levelBonus).isEqualByComparingTo("0");
    }
}
