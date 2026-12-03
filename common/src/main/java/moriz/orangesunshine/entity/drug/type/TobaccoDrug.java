package moriz.orangesunshine.entity.drug.type;

import moriz.orangesunshine.entity.drug.DrugType;

public class TobaccoDrug extends SimpleDrug {
    public TobaccoDrug(double decSpeed, double decSpeedPlus) {
        super(DrugType.TOBACCO, decSpeed, decSpeedPlus);
    }

    @Override
    public float desaturationHallucinationStrength() {
        return (float)getActiveValue() * 0.2F;
    }
}
