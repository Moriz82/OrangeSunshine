package moriz.orangesunshine.entity.drug.type;

import moriz.orangesunshine.entity.drug.DrugType;

public class PowerDrug extends SimpleDrug {
    public PowerDrug(double decSpeed, double decSpeedPlus) {
        super(DrugType.POWER, decSpeed, decSpeedPlus, true);
    }

    @Override
    public float soundVolumeModifier() {
        return 1 - (float) getActiveValue();
    }

    @Override
    public float desaturationHallucinationStrength() {
        return (float)getActiveValue() * 0.75F;
    }

    @Override
    public float motionBlur() {
        return (float) getActiveValue() * 0.3F;
    }
}
