package mod.gottsch.forge.gottschcore.mobset;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mod.gottsch.forge.gottschcore.json.StrictCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Optional;

/**
 * A named set of mobs to spawn from. It holds one of two things, never both:
 * <ul>
 *     <li>{@code mobs} - weighted mobs, drawn one at a time. {@code count} is how many mobs.</li>
 *     <li>{@code groups} - weighted {@link MobGroup}s, each spawning whole. {@code count} is how many
 *     groups.</li>
 * </ul>
 * A set of groups has an empty {@link #getMobs()}, so a consumer that only knows {@code mobs} sees a
 * set with nothing to draw rather than half of a group.
 *
 * @author by Mark Gottschling on 9/18/2025
 */
public class MobSetData {

    // id of set
    private final ResourceLocation id;
    // category of set
    private final String category;
    // count of mobs. vanilla NumberProvider does not provide a CODEC,
    // therefor a simple count class is being used.
    private final MobCount count;
    //
    private final List<WeightedMob> mobWeights;
    // whole line-ups, instead of mobWeights
    private final List<MobGroup> groups;
    private final boolean replace;

    // a Codec to parse this data from a JSON file.
    public static final Codec<MobSetData> CODEC = RecordCodecBuilder.<Parsed>create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("id").forGetter(Parsed::id),
            Codec.STRING.fieldOf("category").forGetter(Parsed::category),
            MobCount.CODEC.fieldOf("count").forGetter(Parsed::count),
            StrictCodecs.strictOptionalFieldOf(WeightedMob.CODEC.listOf(), "mobs").forGetter(Parsed::mobs),
            StrictCodecs.strictOptionalFieldOf(MobGroup.CODEC.listOf(), "groups").forGetter(Parsed::groups),
            Codec.BOOL.optionalFieldOf("replace", false).forGetter(Parsed::replace)
    ).apply(instance, Parsed::new)).comapFlatMap(Parsed::validate, Parsed::of);

    /** The JSON as written, before it is known to hold exactly one of mobs and groups. */
    private record Parsed(ResourceLocation id, String category, MobCount count, Optional<List<WeightedMob>> mobs,
                          Optional<List<MobGroup>> groups, boolean replace) {

        private DataResult<MobSetData> validate() {
            if (mobs.isPresent() == groups.isPresent()) {
                return DataResult.error(() -> "mob set " + id + " needs either \"mobs\" or \"groups\""
                        + (mobs.isPresent() ? ", not both" : ""));
            }
            if (groups.isPresent() && groups.get().isEmpty()) {
                return DataResult.error(() -> "mob set " + id + " has an empty \"groups\"");
            }
            return DataResult.success(new MobSetData(id, category, count, mobs.orElse(List.of()),
                    groups.orElse(List.of()), replace));
        }

        private static Parsed of(MobSetData data) {
            return new Parsed(data.id, data.category, data.count,
                    data.hasGroups() ? Optional.empty() : Optional.of(data.mobWeights),
                    data.hasGroups() ? Optional.of(data.groups) : Optional.empty(), data.replace);
        }
    }


    public MobSetData(ResourceLocation id, String category, int num, List<WeightedMob> mobs) {
        this(id, category, num, num, mobs, false);
    }
    public MobSetData(ResourceLocation id, String category, int min, int max, List<WeightedMob> mobs, boolean replace) {
        this(id, category, new MobCount(min, max), mobs, replace);
    }

    public MobSetData(ResourceLocation id, String category, MobCount count, List<WeightedMob> mobs, boolean replace) {
        this(id, category, count, mobs, List.of(), replace);
    }

    private MobSetData(ResourceLocation id, String category, MobCount count, List<WeightedMob> mobs,
                       List<MobGroup> groups, boolean replace) {
        this.id = id;
        this.category = category;
        this.count = count;
        this.mobWeights = mobs;
        this.groups = List.copyOf(groups);
        this.replace = replace;
    }

    public MobSetData withMobs(List<WeightedMob> list) {
        return new MobSetData(this.id, this.category, this.count, list, this.replace);
    }

    /** A set of whole groups. */
    public static MobSetData ofGroups(ResourceLocation id, String category, MobCount count, List<MobGroup> groups, boolean replace) {
        return new MobSetData(id, category, count, List.of(), groups, replace);
    }

    /** This set holding {@code list} instead, and no single mobs. */
    public MobSetData withGroups(List<MobGroup> list) {
        return new MobSetData(this.id, this.category, this.count, List.of(), list, this.replace);
    }

    public MobSetData withCount(MobCount count) {
        return new MobSetData(this.id, this.category, count, this.mobWeights, this.groups, this.replace);
    }

    public String getCategory() {
        return category;
    }

    public MobCount getCount() {
        return count;
    }

    public List<WeightedMob> getMobs() {
        return mobWeights;
    }

    /** The groups, or empty for a set of single mobs. */
    public List<MobGroup> getGroups() {
        return groups;
    }

    /** Whether this set spawns whole groups rather than single mobs. */
    public boolean hasGroups() {
        return !groups.isEmpty();
    }

    /** Draws one group by weight. Empty for a set of single mobs. */
    public Optional<MobGroup> drawGroup(RandomSource random) {
        int total = groups.stream().mapToInt(MobGroup::weight).sum();
        if (total <= 0) {
            return Optional.empty();
        }
        int roll = random.nextInt(total);
        for (MobGroup group : groups) {
            roll -= group.weight();
            if (roll < 0) {
                return Optional.of(group);
            }
        }
        return Optional.empty();
    }

    public ResourceLocation getId() {
        return id;
    }

    public boolean isReplace() {
        return replace;
    }

    @Override
    public String toString() {
        return "MobSetData{" +
                "category='" + category + '\'' +
                ", name=" + id +
                ", count=" + count +
                ", mobWeights=" + mobWeights +
                ", groups=" + groups +
                '}';
    }
}
