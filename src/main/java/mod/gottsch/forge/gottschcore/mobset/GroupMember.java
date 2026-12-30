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

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mod.gottsch.forge.gottschcore.json.StrictCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * One kind of follower in a {@link MobGroup}.
 *
 * <ul>
 *     <li>{@code id} - the mob.</li>
 *     <li>{@code count} - how many: a number, or {@code {"min": 1, "max": 3}}. Default 1.</li>
 *     <li>{@code chance} - how often it comes along at all, 0 to 1. Default 1. Rolled once for the
 *     whole entry, not once per mob.</li>
 *     <li>{@code pet} - it belongs to the leader. GottschCore only carries the flag; what it means is
 *     up to the consuming mod (see {@code ProximityMobSetSpawnerBlockEntity#onGroupSpawned}).</li>
 * </ul>
 *
 * @author Mark Gottschling on 12/27/2026
 */
public record GroupMember(ResourceLocation id, MobCount count, float chance, boolean pet) {

    private static final Codec<MobCount> COUNT_CODEC = Codec.either(Codec.intRange(0, Integer.MAX_VALUE), MobCount.CODEC).xmap(
            either -> either.map(number -> new MobCount(number, number), range -> range),
            count -> count.getMin() == count.getMax() ? Either.left(count.getMin()) : Either.right(count));

    public static final Codec<GroupMember> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(GroupMember::id),
            StrictCodecs.strictOptionalFieldOf(COUNT_CODEC, "count", new MobCount(1, 1)).forGetter(GroupMember::count),
            StrictCodecs.strictOptionalFieldOf(Codec.floatRange(0.0F, 1.0F), "chance", 1.0F).forGetter(GroupMember::chance),
            StrictCodecs.strictOptionalFieldOf(Codec.BOOL, "pet", false).forGetter(GroupMember::pet)
    ).apply(instance, GroupMember::new));

    /** Rolls the chance, then the count: how many of this mob come along this time. */
    public int roll(RandomSource random) {
        if (chance < 1.0F && random.nextFloat() >= chance) {
            return 0;
        }
        return Mth.nextInt(random, count.getMin(), count.getMax());
    }
}
