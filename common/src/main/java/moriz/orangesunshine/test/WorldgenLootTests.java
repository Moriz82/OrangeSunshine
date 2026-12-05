package moriz.orangesunshine.test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.block.PSBlocks;
import moriz.orangesunshine.item.PSItems;
import moriz.orangesunshine.mixin.LootTableAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * GameTests for the world generation and loot of Plan 3 Task 13 (feature spec sections 7 and 11,
 * bugs 15.2, 15.3, 15.4 and 15.8).
 */
final class WorldgenLootTests {
    static final String SAN_PEDRO_LOOT = "san_pedro_loot_has_no_duplicate_pools";

    private WorldgenLootTests() {
    }

    /**
     * FS 15.2: no two pools of the San Pedro loot table have the same conditions, every break drops
     * {@code san_pedro}, a grown plant (age 15) also drops {@code san_pedro_seeds}, and a break with
     * shears drops the cutting ({@code san_pedro_plant}).
     */
    static void sanPedroLootHasNoDuplicatePools(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block plant = PSBlocks.SAN_PEDRO_BLOCK;
        LootTable table = level.getServer().reloadableRegistries().getLootTable(plant.getLootTable().orElseThrow());
        helper.assertFalse(table == LootTable.EMPTY, "san_pedro_plant has a loot table");
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<String> conditions = new ArrayList<>();
        for (LootPool pool : ((LootTableAccessor) table).orangesunshine$getPools()) {
            JsonElement json = LootPool.CODEC.encodeStart(ops, pool).getOrThrow();
            JsonElement poolConditions = json.getAsJsonObject().get("conditions");
            conditions.add(poolConditions == null ? "[]" : poolConditions.toString());
        }
        helper.assertTrue(new HashSet<>(conditions).size() == conditions.size(),
                "the San Pedro loot pools have distinct conditions, got " + conditions);

        Item cutting = BuiltInRegistries.ITEM.getValue(OrangeSunshine.id("san_pedro_plant"));
        BlockPos pos = helper.absolutePos(RegistryCoverageTests.TARGET);
        BlockState young = plant.defaultBlockState().setValue(CactusBlock.AGE, 0);
        BlockState grown = plant.defaultBlockState().setValue(CactusBlock.AGE, CactusBlock.MAX_AGE);
        Set<Item> youngDrops = items(Block.getDrops(young, level, pos, null, null, ItemStack.EMPTY));
        Set<Item> grownDrops = items(Block.getDrops(grown, level, pos, null, null, ItemStack.EMPTY));
        Set<Item> shearDrops = items(Block.getDrops(young, level, pos, null, null, new ItemStack(Items.SHEARS)));
        helper.assertTrue(youngDrops.equals(Set.of(PSItems.SAN_PEDRO)), "a young San Pedro drops only san_pedro, got " + youngDrops);
        helper.assertTrue(grownDrops.equals(Set.of(PSItems.SAN_PEDRO, PSItems.SAN_PEDRO_SEEDS)),
                "a grown San Pedro drops san_pedro and san_pedro_seeds, got " + grownDrops);
        helper.assertTrue(shearDrops.contains(cutting), "a San Pedro broken with shears drops the cutting san_pedro_plant, got " + shearDrops);
        helper.succeed();
    }

    private static Set<Item> items(List<ItemStack> stacks) {
        Set<Item> items = new HashSet<>();
        stacks.forEach(stack -> items.add(stack.getItem()));
        return items;
    }
}
