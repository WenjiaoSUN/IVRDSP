package Solution;

import Instance.Driver;
import Instance.Instance;
import Instance.InstanceReader;

import java.io.IOException;
import java.util.ArrayList;

public class Schedules {
    private  Instance instance;
    private ArrayList<DriverSchedule> driverSchedules;

    public Schedules(){
        this.driverSchedules =new ArrayList<>();
    }

    public ArrayList<DriverSchedule> getSchedules() {
        return driverSchedules;
    }
    public void addSchedule(DriverSchedule driverSchedule){
        this.driverSchedules.add(driverSchedule);
    }


    public int nbTimesOfTripShowUp(int idOfTrip){
        int nbOfTripShowUp=0;

        for(int s=0;s< driverSchedules.size();s++){
            DriverSchedule driverSchedule =this.getSchedules().get(s);

            for(int i=0;i<driverSchedule.getSchedule().size();i++){
                int idTripInSchedule = driverSchedule.getSchedule().get(i).getIdOfTrip();
                if(idTripInSchedule==idOfTrip){
                    nbOfTripShowUp++;
                }

            }

        }
        return nbOfTripShowUp;
    }

    @Override
    public String toString() {
        String s ="Schedules: \n";
        for(DriverSchedule driverSchedules1: driverSchedules){
            s+=driverSchedules1;
        }
        return s;
    }

    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt");

        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);
        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt",instance);
        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);
        int sizeOfSchedules=schedules.getSchedules().size();
        for(int s=0; s<sizeOfSchedules;s++){
            DriverSchedule driverSchedule=schedules.driverSchedules.get(s);

        }
    }
}
