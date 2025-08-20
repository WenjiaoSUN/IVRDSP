package SolutionOfInstance;
import Instance.Trip;
import Instance.Instance;

public class CombinedInformation {
    private Instance instance;
    private int idCombinedTrip;
    private int idDrivingDriver;
    private int idLeadingVehicle;
    public CombinedInformation(Instance instance,int idCombinedTrip, int idDrivingDriver, int idLeadingVehicle){
        this.instance=instance;
        this.idCombinedTrip = idCombinedTrip;
        this.idDrivingDriver = idDrivingDriver;
        this.idLeadingVehicle = idLeadingVehicle;
    }

    public Trip getCombinedTrip(){
        Trip combineTrip=null;
        for (int t=0;t<instance.getNbTrips();t++){
            int idTrip=instance.getTrip(t).getIdOfTrip();
            if(idTrip==idCombinedTrip){
                combineTrip=instance.getTrip(idTrip);
                break;
            }
        }
        return combineTrip;
    }

    public int getIdCombinedTrip(){
        return idCombinedTrip;
    }

    public int getIdDrivingDriver() {
        return idDrivingDriver;
    }

    public int getIdLeadingVehicle() {
        return idLeadingVehicle;
    }

    public boolean whetherDriverDrivingInCurrentCombineTrip(int idDriver){
        if(idDriver!=this.idDrivingDriver){
            return false;
        }else {
            return true;
        }

    }

    public boolean whetherVehicleLeadingInCurrentCombineTrip(int idLeadingVehicle){
        if(idLeadingVehicle!=this.idLeadingVehicle){
            return false;
        }else {
            return true;
        }

    }

    @Override
    public String toString() {
        return "CombinedTripInfo{" +
                "idCombinedTrip=" + idCombinedTrip +
                ", idDrivingDri=" + idDrivingDriver +
                ", idLeadingVeh=" + idLeadingVehicle +
                '}';
    }
}
