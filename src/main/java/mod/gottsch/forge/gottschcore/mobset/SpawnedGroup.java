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

import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * A {@link MobGroup} that is in the world: the leader, and every member that found room. A member
 * that rolled out or could not be placed is simply not in the list.
 *
 * @author Mark Gottschling on 12/27/2026
 */
public record SpawnedGroup(MobGroup group, LivingEntity leader, List<Member> members) {

    /** One spawned follower, with the entry it came from. */
    public record Member(GroupMember entry, LivingEntity mob) {
    }

    /** The followers marked {@code pet}. */
    public List<LivingEntity> pets() {
        return members.stream().filter(member -> member.entry().pet()).map(Member::mob).toList();
    }
}
