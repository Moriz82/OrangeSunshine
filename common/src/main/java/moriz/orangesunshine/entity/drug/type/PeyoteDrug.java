package moriz.orangesunshine.entity.drug.type;

import moriz.orangesunshine.entity.drug.DrugType;

public class PeyoteDrug extends SimpleDrug {
    public PeyoteDrug(double decSpeed, double decSpeedPlus) {
        super(DrugType.PEYOTE, decSpeed, decSpeedPlus);
    }

    @Override
    public float colorHallucinationStrength() {
        return (float) getActiveValue() * 0.3F;
    }

    @Override
    public float contextualHallucinationStrength() {
        return (float) getActiveValue() * 0.6F;
    }
}
