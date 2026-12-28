/*
 * This file is part of  GottschCore.
 * Copyright (c) 2026 Mark Gottschling (gottsch)
 *
 * GottschCore is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * GottschCore is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with GottschCore.  If not, see <http://www.gnu.org/licenses/lgpl>.
 */
package mod.gottsch.forge.gottschcore.mobset;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Mob sets that hold whole groups: what parses, what is refused, how groups are drawn, and how two
 * data packs' versions of one set combine.
 *
 * @author Mark Gottschling on 12/27/2026
 */
class MobGroupTest {

    private static final ResourceLocation MAGE = new ResourceLocation("test:mage");
    private static final ResourceLocation HOUND = new ResourceLocation("test:hound");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static DataResult<MobSetData> parse(String body) {
        JsonElement json = JsonParser.parseString(
                "{\"id\":\"test:set\",\"category\":\"test\",\"count\":{\"min\":1,\"max\":1}," + body + "}");
        return MobSetData.CODEC.parse(JsonOps.INSTANCE, json);
    }

    private static MobSetData set(String body) {
        return parse(body).getOrThrow(false, message -> { });
    }

    @Test
    void aFullGroupParses() {
        MobSetData data = set("\"groups\":[{\"weight\":3,\"leader\":\"test:mage\",\"members\":["
                + "{\"id\":\"test:hound\",\"count\":{\"min\":1,\"max\":2},\"chance\":0.5,\"pet\":true}]}]");

        assertTrue(data.hasGroups());
        assertTrue(data.getMobs().isEmpty());
        assertEquals(List.of(new MobGroup(3, MAGE,
                List.of(new GroupMember(HOUND, new MobCount(1, 2), 0.5F, true)))), data.getGroups());
    }

    @Test
    void aMemberNeedsOnlyAnId() {
        MobSetData data = set("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\",\"members\":[{\"id\":\"test:hound\"}]}]");
        assertEquals(new GroupMember(HOUND, new MobCount(1, 1), 1.0F, false), data.getGroups().get(0).members().get(0));
    }

    @Test
    void aCountMayBeANumber() {
        MobSetData data = set("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\",\"members\":[{\"id\":\"test:hound\",\"count\":3}]}]");
        assertEquals(new MobCount(3, 3), data.getGroups().get(0).members().get(0).count());
    }

    @Test
    void aLeaderMayBeAlone() {
        assertTrue(set("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\"}]").getGroups().get(0).members().isEmpty());
    }

    @Test
    void aSetOfMobsStillParses() {
        MobSetData data = set("\"mobs\":[{\"id\":\"test:mage\",\"weight\":10}]");
        assertFalse(data.hasGroups());
        assertEquals(List.of(new WeightedMob(MAGE, 10)), data.getMobs());
        assertTrue(data.drawGroup(RandomSource.create(1L)).isEmpty());
    }

    @Test
    void whatIsWrongIsRefusedRatherThanDefaulted() {
        String group = "{\"weight\":1,\"leader\":\"test:mage\"}";
        assertTrue(parse("\"mobs\":[],\"groups\":[" + group + "]").error().isPresent(), "both");
        assertTrue(parse("\"replace\":false").error().isPresent(), "neither");
        assertTrue(parse("\"groups\":[]").error().isPresent(), "no groups");
        assertTrue(parse("\"groups\":[{\"weight\":0,\"leader\":\"test:mage\"}]").error().isPresent(), "weight 0");
        assertTrue(parse("\"groups\":[{\"weight\":1}]").error().isPresent(), "no leader");
        assertTrue(parse("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\",\"members\":[{\"id\":\"test:hound\",\"chance\":5}]}]")
                .error().isPresent(), "chance over 1");
        assertTrue(parse("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\",\"members\":[{\"id\":\"test:hound\",\"count\":\"two\"}]}]")
                .error().isPresent(), "count is a word");
    }

    @Test
    void bothKindsSurviveARoundTrip() {
        for (String body : List.of("\"mobs\":[{\"id\":\"test:mage\",\"weight\":10}]",
                "\"groups\":[{\"weight\":3,\"leader\":\"test:mage\",\"members\":[{\"id\":\"test:hound\",\"count\":2,\"pet\":true}]}]")) {
            MobSetData data = set(body);
            JsonElement json = MobSetData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow(false, message -> { });
            MobSetData again = MobSetData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(false, message -> { });
            assertEquals(data.getMobs(), again.getMobs());
            assertEquals(data.getGroups(), again.getGroups());
        }
    }

    @Test
    void groupsAreDrawnByWeight() {
        MobGroup common = new MobGroup(3, MAGE, List.of());
        MobGroup rare = new MobGroup(1, HOUND, List.of());
        MobSetData data = MobSetData.ofGroups(new ResourceLocation("test:set"), "test", new MobCount(1, 1),
                List.of(common, rare), false);
        RandomSource random = RandomSource.create(42L);
        int hits = 0;
        for (int i = 0; i < 4000; i++) {
            if (data.drawGroup(random).orElseThrow() == common) {
                hits++;
            }
        }
        assertEquals(3000, hits, 150);
    }

    @Test
    void aMemberRollsItsChanceAndItsCount() {
        RandomSource random = RandomSource.create(42L);
        GroupMember never = new GroupMember(HOUND, new MobCount(1, 1), 0.0F, true);
        GroupMember sometimes = new GroupMember(HOUND, new MobCount(1, 2), 0.25F, true);
        int came = 0;
        for (int i = 0; i < 4000; i++) {
            assertEquals(0, never.roll(random));
            int count = sometimes.roll(random);
            assertTrue(count >= 0 && count <= 2);
            if (count > 0) {
                came++;
            }
        }
        assertEquals(1000, came, 120);
    }

    @Test
    void twoPacksGroupsCombine() {
        MobSetData first = set("\"groups\":[{\"weight\":5,\"leader\":\"test:mage\"}]");
        MobSetData second = set("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\"},{\"weight\":2,\"leader\":\"test:hound\"}]");
        assertEquals(List.of(new MobGroup(1, MAGE, List.of()), new MobGroup(2, HOUND, List.of())),
                MobSetDataHandler.mergeMobSetData(first, second).getGroups());
    }

    @Test
    void theLaterPackWinsWhenOneHasMobsAndTheOtherGroups() {
        MobSetData mobs = set("\"mobs\":[{\"id\":\"test:hound\",\"weight\":10}]");
        MobSetData groups = set("\"groups\":[{\"weight\":1,\"leader\":\"test:mage\"}]");

        MobSetData toGroups = MobSetDataHandler.mergeMobSetData(mobs, groups);
        assertTrue(toGroups.hasGroups() && toGroups.getMobs().isEmpty());

        MobSetData toMobs = MobSetDataHandler.mergeMobSetData(groups, mobs);
        assertFalse(toMobs.hasGroups());
        assertEquals(1, toMobs.getMobs().size());
    }
}
