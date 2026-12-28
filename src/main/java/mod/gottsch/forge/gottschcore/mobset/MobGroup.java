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

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mod.gottsch.forge.gottschcore.json.StrictCodecs;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * A fixed line-up in a mob set: a leader and the {@link GroupMember}s that come with it. Where a
 * set's {@code mobs} are drawn one at a time, a group is drawn once and spawns together, so a mage
 * always arrives with its hound rather than a set of the two giving two hounds.
 *
 * <p>{@code members} may be left out: a leader on its own is a valid group, so one set can mix lone
 * mobs with escorted ones by weight.
 *
 * @author Mark Gottschling on 12/27/2026
 */
public record MobGroup(int weight, ResourceLocation leader, List<GroupMember> members) {

    public static final Codec<MobGroup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("weight").forGetter(MobGroup::weight),
            ResourceLocation.CODEC.fieldOf("leader").forGetter(MobGroup::leader),
            StrictCodecs.strictOptionalFieldOf(GroupMember.CODEC.listOf(), "members", List.of()).forGetter(MobGroup::members)
    ).apply(instance, MobGroup::new));

    public MobGroup {
        members = List.copyOf(members);
    }

    /** The same leader with the same members, whatever the weight. */
    public boolean sameLineUp(MobGroup other) {
        return leader.equals(other.leader) && members.equals(other.members);
    }
}
