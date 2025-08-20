package Solution;

import Instance.Instance;

import java.util.ArrayList;

public class ChangeOverInfors {
    private  Instance instance;
    private ArrayList<DriverChangeOverInfor> changeOverInfors;

    public ChangeOverInfors(Instance instance) {
        this.instance = instance;
        this.changeOverInfors = new ArrayList<DriverChangeOverInfor>();
    }

    public Instance getInstance() {
        return instance;
    }

    public ArrayList<DriverChangeOverInfor> getDriverChangeOverInfors() {
        return changeOverInfors;
    }

    public void addChangeOverInfor(DriverChangeOverInfor driverChangeOverInfor){
        this.changeOverInfors.add(driverChangeOverInfor);
    }

    @Override
    public String toString() {
        return "ChangeOverInfors{" +
                "instance=" + instance +
                ", changeOverInfors=" + changeOverInfors +
                '}';
    }
}
