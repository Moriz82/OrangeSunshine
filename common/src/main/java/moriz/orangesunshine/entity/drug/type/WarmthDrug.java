package moriz.orangesunshine.entity.drug.type;

import moriz.orangesunshine.entity.drug.DrugType;

public class WarmthDrug extends SimpleDrug {
    public WarmthDrug(double decSpeed, double decSpeedPlus) {
        super(DrugType.WARMTH, decSpeed, decSpeedPlus, true);
    }

    @Override
    public float bloomHallucinationStrength() {
        return (float)getActiveValue() * 0.5F;
    }

    @Override
    public float superSaturationHallucinationStrength() {
        return (float)getActiveValue() * 0.1F;
    }
}
