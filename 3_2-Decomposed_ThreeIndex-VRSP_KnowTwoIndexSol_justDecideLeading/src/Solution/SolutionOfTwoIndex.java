package Solution;

import Instance.Instance;
import java.util.ArrayList;

public class SolutionOfTwoIndex {
    private ArrayList<VehicleRoute> routes; //there are many vehicle's path
    private ArrayList<DriverSchedule> schedules; //there are many crews' path
    private ArrayList<DriverChangeOverInfor> changeOverInfors;

    public SolutionOfTwoIndex() {
        this.schedules = new ArrayList<DriverSchedule>();
        this.routes = new ArrayList<VehicleRoute>();
        this.changeOverInfors = new ArrayList<DriverChangeOverInfor>();
    }
    
    public ArrayList<VehicleRoute> getRoutes() {
        return routes;
    }

    public ArrayList<DriverSchedule> getSchedules() {
        return schedules;
    }

    public ArrayList<DriverChangeOverInfor> getChangeOverInfors() {
        return this.changeOverInfors;
    }

    public void addDriverSchedule(DriverSchedule driverSchedule) {
        this.schedules.add(driverSchedule);
    }

    public void addVehicleRoute(VehicleRoute vehicleRoute) {
        this.routes.add(vehicleRoute);
    }

    public void addChangeOverInfor(DriverChangeOverInfor driverChangeOverInfor) {
        this.changeOverInfors.add(driverChangeOverInfor);
    }

    @Override
    public String toString() {
//        String s =  "SolutionOfTwoIndex: \n" ;
//        for(int v=0;v<routes.size();v++){
//            VehicleRoute vehicleRoute=this.routes.get(v);
//            s+="vehicle route "+v+": ";
//            for(int t=0;t<vehicleRoute.getTripsInPath().size();t++) {
//               s+= " "+vehicleRoute.getTrip(t).getIdOfTrip();
//            }
//            s+="\n";
//        }
//
//        for(int d=0;d<schedules.size();d++){
//            DriverSchedule driverSchedule=this.schedules.get(d);
//            s+="driver schedule "+d+": ";
//            for(int w=0;w<driverSchedule.getSchedule().size();w++){
//                s+=" "+driverSchedule.getSchedule().get(w);
//            }
//            s+="\n";
//        }
//        return s;
        return "SolutionOfTwoIndex{ \n" +
                " routes=" + routes +"\n"+
                " schedules=" + schedules +"\n"+
                " changeOverInfors=" + changeOverInfors +"\n"+
                '}';

    }
}
