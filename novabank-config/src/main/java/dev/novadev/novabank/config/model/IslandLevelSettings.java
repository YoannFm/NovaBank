package dev.novadev.novabank.config.model;

import dev.novadev.novabank.core.text.ConsoleText;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Valeur de la banque d'une ile ajoutee au niveau de l'ile (sections {@code integrations.superiorskyblock2} et
 * {@code integrations.bentobox}).
 *
 * @param enabled    actif seulement si le plugin vise est installe
 * @param source     ce qui est compte : prix NovaBank ou valeurs des blocs de l'hote (SuperiorSkyblock2 ; toujours
 *                   NOVABANK pour BentoBox)
 * @param target     bonus alimente en mode NOVABANK (SuperiorSkyblock2 ; toujours LEVEL pour BentoBox)
 * @param multiplier valeur de la banque multipliee par ce coefficient (zero ou plus)
 */
public record IslandLevelSettings(boolean enabled, Source source, Target target, BigDecimal multiplier) {

    /** Ce que la banque de l'ile ajoute a l'ile. */
    public enum Source {
        /** Valeur NovaBank de la banque (prix des items), dans le bonus choisi par {@code apply-to}. */
        NOVABANK,
        /**
         * Chaque bloc en banque compte avec ses valeurs de SuperiorSkyblock2 (worth et level), comme s'il etait pose
         * sur l'ile ; {@code apply-to} est alors sans effet.
         */
        BLOCKS
    }

    /** Bonus de SuperiorSkyblock2 qui recoit la valeur de la banque. */
    public enum Target {
        /** Bonus de valeur : le niveau en decoule par la formule de SuperiorSkyblock2. */
        WORTH,
        /** Bonus de niveau : ajoute tel quel au niveau. */
        LEVEL
    }

    /**
     * @throws NullPointerException     si le bonus ou le coefficient est nul
     * @throws IllegalArgumentException si le coefficient est negatif
     */
    public IslandLevelSettings {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(multiplier, "multiplier");
        if (multiplier.signum() < 0) {
            throw new IllegalArgumentException(ConsoleText.tr("multiplier negatif : {0}", multiplier));
        }
    }

    /** @return la configuration par defaut : desactive, prix NovaBank, bonus de valeur, coefficient 1 */
    public static IslandLevelSettings disabled() {
        return new IslandLevelSettings(false, Source.NOVABANK, Target.WORTH, BigDecimal.ONE);
    }
}
