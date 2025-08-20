package Solution;

import Instance.Trip;
import Instance.Instance;
import Instance.InstanceReader;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;

public class SchedulesReader {
    private String fileName;
    private Instance instance;

    public SchedulesReader(String fileName,Instance instance) throws FileNotFoundException, IOException {
        this.fileName=fileName;
        this.instance=instance;
    }
    public Schedules readFile(){
        try{
            Schedules schedules= new Schedules();
            FileReader reader= new FileReader(fileName);
            BufferedReader buffer = new BufferedReader(reader);
            //read the file
            String line = buffer.readLine();//read the first line
           while (line.startsWith("//")||line.isEmpty()){
               line= buffer.readLine();
           }
           while(line!=null&&line.startsWith("driver")){
               String[] values;
               values=line.split(" ");
               int index= 1;
               DriverSchedule driverSchedule = new DriverSchedule(instance,Integer.valueOf(values[index]));
               driverSchedule.setIdOfDriver(Integer.valueOf(values[1]));
               driverSchedule.setIdOfDepot(Integer.valueOf(values[2]));
               driverSchedule.setIndexDepotAsStartingPoint(Integer.valueOf(values[3]));
               driverSchedule.setIndexDepotAsEndingPoint(Integer.valueOf(values[values.length-1]));
               int i=0;
               for(int j= 4;j<values.length-1;j=j+2){
                   int idOfTrip= Integer.valueOf(values[j]);
                   Trip trip =instance.getTrip(idOfTrip);
                   int k=j+1;
                   boolean whetherOperating = Boolean.parseBoolean(String.valueOf(values[k]));
                   TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(trip,whetherOperating);
                   driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                   //driverSchedule.setSchedule(i,Integer.valueOf(values[j]));
                   i++;
               }
               schedules.addSchedule(driverSchedule);
               line= buffer.readLine();
           }
            //according to the line we build ]
            buffer.close();
            reader.close();
            return schedules;
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt");

        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);
        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt",instance);
        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);


    }

}
