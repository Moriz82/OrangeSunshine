package moriz.orangesunshine.block;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.mixin.BlockSetTypeInvoker;
import moriz.orangesunshine.mixin.WoodTypeInvoker;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;

public interface PSWoodTypes {
    BlockSetType JUNIPER_SET = registerBlockSet("juniper");
    WoodType JUNIPER = registerWood("juniper", JUNIPER_SET);

    static BlockSetType registerBlockSet(String name) {
        return BlockSetTypeInvoker.orangesunshine$register(new BlockSetType(OrangeSunshine.id(name).toString()));
    }

    static WoodType registerWood(String name, BlockSetType blockSetType) {
        return WoodTypeInvoker.orangesunshine$register(new WoodType(OrangeSunshine.id(name).toString(), blockSetType));
    }
}
