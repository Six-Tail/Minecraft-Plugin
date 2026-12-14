package kr.kkori.rpg.skill;

import kr.kkori.rpg.RpgPlugin;
import kr.kkori.rpg.gear.WeaponKind;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTest {

    private final SkillSettings settings = new SkillSettings(YamlConfiguration.loadConfiguration(new InputStreamReader(
            RpgPlugin.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8)));

    @Test
    void everyWeaponHasOneSkillPerInput() {
        for (WeaponKind weapon : WeaponKind.values()) {
            assertEquals(List.of(Input.values()), Skill.of(weapon).stream().map(Skill::input).toList());
        }
        assertEquals(1, settings.requiredLevel(Skill.PIERCE));
        assertEquals(5, settings.requiredLevel(Skill.VENOM));
        assertEquals(20, settings.requiredLevel(Skill.FROST));
    }

    /** 설정이 빠지면 0이 되어 아무 일도 일어나지 않거나 쉬지 않고 쓸 수 있게 된다. */
    @Test
    void everySkillIsConfigured() {
        for (Skill skill : Skill.values()) {
            if (skill.input() == Input.PASSIVE) {
                assertNotEquals(SkillSettings.Effects.NONE, settings.effects(skill), skill.key());
                continue;
            }
            assertTrue(settings.of(skill).cooldownTicks() > 0, skill.key());
            boolean support = List.of(Skill.ENDURE, Skill.SMOKE_VEIL, Skill.HUNTING_HOUR, Skill.TURTLE_SHELL).contains(skill);
            assertEquals(support, settings.of(skill).power() == 0, skill.key());
            assertTrue(!skill.input().isUltimate() || settings.of(skill).cooldownTicks() >= 600, skill.key());
        }
        assertEquals(6, settings.baseAttack(WeaponKind.SWORD, 6));
        assertTrue(settings.baseAttack(WeaponKind.SPEAR, 3) > 3);
        assertEquals(settings.baseAttack(WeaponKind.BOW, 1), settings.baseAttack(WeaponKind.BOW, 50)); // 활을 휘두르는 힘과 무관
    }

    @Test
    void cooldownsCountDownPerPlayerAndSkill() {
        int[] tick = {100};
        Cooldowns cooldowns = new Cooldowns(() -> tick[0]);
        UUID alice = UUID.randomUUID();
        cooldowns.start(alice, Skill.SMASH, 40);
        assertEquals(40, cooldowns.remaining(alice, Skill.SMASH));
        assertEquals(0, cooldowns.remaining(alice, Skill.ENDURE));
        assertEquals(0, cooldowns.remaining(UUID.randomUUID(), Skill.SMASH));
        tick[0] = 139;
        assertEquals(1, cooldowns.remaining(alice, Skill.SMASH));
        cooldowns.clear(UUID.randomUUID());
        assertEquals(1, cooldowns.remaining(alice, Skill.SMASH));
        cooldowns.clear(alice);
        assertEquals(0, cooldowns.remaining(alice, Skill.SMASH));
        cooldowns.start(alice, Skill.SMASH, 40);
        tick[0] = 500;
        assertEquals(0, cooldowns.remaining(alice, Skill.SMASH));
    }

    @Test
    void everySkillHasItsImages() {
        for (Skill skill : Skill.values()) {
            for (String path : List.of("textures/hud/skill_%s.png", "textures/item/skill/%s.png", "items/skill/%s.json")) {
                String file = "resourcepack/assets/kkori/" + path.formatted(skill.key());
                assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of(file)), file);
            }
        }
        assertNotNull(RpgPlugin.class.getResource("/resourcepack.zip"));
    }
}
