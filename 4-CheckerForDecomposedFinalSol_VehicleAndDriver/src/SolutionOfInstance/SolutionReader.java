package SolutionOfInstance;

import Instance.Instance;
import Instance.Trip;
import Instance.InstanceReader;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;

public class SolutionReader {
    private String fileName;
    private Instance instance;

    public SolutionReader(String fileName, Instance instance)throws FileNotFoundException, IOException{
        this.fileName=fileName;
        this.instance=instance;
    }

    public Solution readFile(){
        Solution solution = null;

        try {
            FileReader reader = new FileReader( fileName);
            BufferedReader buffer = new BufferedReader(reader);

            //read the file
            String nameOfSolution = readNextString(buffer);
            int nbVehicles= readNextInteger(buffer);
            int nbDrivers=readNextInteger(buffer);
            double totalCost=readNextDouble(buffer);
            solution = new Solution(nameOfSolution,instance,nbVehicles,nbDrivers,totalCost);
            readVehicleRoutes(buffer,solution);
            readDriverSchedules(buffer,solution);
            if(instance.getMaxPercentageOfCombinedTrip()>0.001){
                readCombinedList(buffer,instance,solution);
            }

        }catch (FileNotFoundException e){
            e.printStackTrace();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return  solution;
    }

    public String  readNextString(BufferedReader buffer)throws IOException{
        String line= buffer.readLine();
        while(line.startsWith("//")|| line.isEmpty()){
            line=buffer.readLine();
        }
        line=line.trim();
        return String.valueOf(line);
    }

    public double readNextDouble(BufferedReader buffer)throws IOException{
        String line = buffer.readLine();// read a line in the file and put it in the line
        while(line.startsWith("//")||line.isEmpty()){
            line=buffer.readLine();
        }
        line = line.trim();// line.trim could let us delete the unexpected space in the line
        return Double.valueOf(line);
    }

    public int readNextInteger(BufferedReader buffer)throws IOException{
        String line = buffer.readLine();
        while(line.startsWith("//")|| line.isEmpty()){
            line=buffer.readLine();
        }
        line=line.trim();
         return Integer.valueOf(line);//这里就是我学的拆箱，将对象类型的整数，取出其值做基本数据类型
    }

    private void readVehicleRoutes(BufferedReader buffer, Solution solution)throws IOException {
        String line = buffer.readLine();
        while(line.startsWith("//")|| line.isEmpty()){
            line= buffer.readLine();
        }
        while(line!=null&&line.startsWith("vehicle")){
            String[] values;
            values=line.split(" ");
            int idVehicle=Integer.valueOf(values[1]);
            int nbTrips=Integer.valueOf(values[2]);
            int idStDepot=Integer.valueOf(values[3]);
            int idEnDepot=Integer.valueOf(values[values.length-1]);
            VehicleRoute vehicleRoute = new VehicleRoute(instance,idVehicle,nbTrips,idStDepot,idEnDepot);
            for(int i=4; i<values.length-1;i++){
                int idTrip=Integer.valueOf(values[i]);
                Trip trip=instance.getTrip(idTrip);
                vehicleRoute.addTrip(trip);
                //don't forget update the line to next line
            }
            solution.vehicleRoutes.add(vehicleRoute);
            line= buffer.readLine();
        }
    }

    public void  readDriverSchedules(BufferedReader buffer, Solution solution)throws IOException{
        String line = buffer.readLine();
        while(line.startsWith("//")|| line.isEmpty()){
            line= buffer.readLine();
        }
       while(line!=null&& line.startsWith("driver")){
           String[] values;
           values=line.split(" ");
           int idDriver=Integer.valueOf(values[1]);
           int nbTrips=Integer.valueOf(values[2]);
           int idDepot=Integer.valueOf(values[3]);
           DriverSchedule driverSchedule= new DriverSchedule(instance,idDriver,nbTrips,idDepot);
           for(int i=4; i<values.length-1; i=i+2){
               int idTrip=Integer.valueOf(values[i]);
               int indexWhetherDriving=i+1;
               Trip trip = instance.getTrip(idTrip);
               boolean whetherDriving = Boolean.parseBoolean(String.valueOf(values[indexWhetherDriving]));
               TripWithWorkingStatus tripWithWorkingStatus= new TripWithWorkingStatus(trip,whetherDriving);
               driverSchedule.addTripWithWorkingStatus(tripWithWorkingStatus);
           }
           solution.driverSchedules.add(driverSchedule);
           //update the current line to next line
           line= buffer.readLine();
       }
    }


//
//    private void  readCombinedList(BufferedReader buffer, Instance instance, Solution solution)throws IOException{
//        String line = buffer.readLine();
//        while(line.isEmpty()||line.startsWith("//")  ){
//            line= buffer.readLine();
//        }
//        while(line!=null&& line.startsWith("combine")){
//            String[] values;
//            values= line.split(" ");
//            for(int c=0;c<instance.getNbCombinedTrips();c++){
//                int idTrip=Integer.valueOf(values[1]);
//                int idDriver=Integer.valueOf(values[2]);
//                int idVehicle=Integer.valueOf(values[3]);
//                CombinedInformation combinedInformation = new CombinedInformation(instance,idTrip,idDriver,idVehicle);
//                solution.combinedInformationArrayList.add(combinedInformation);
//            }
//            //update the current line to next line
//            line= buffer.readLine();
//        }
//    }

    private void readCombinedList(BufferedReader buffer, Instance instance, Solution solution) throws IOException {
        String line = buffer.readLine();

        while (line != null && (line.isEmpty() || line.startsWith("//"))) {
            line = buffer.readLine();
        }

        while (line != null && line.startsWith("combine")) {
            String[] values = line.split(" ");

            if (values.length >= 4) {  // Make sure there are enough elements in the array
                int idTrip = Integer.valueOf(values[1]);
                int idDriver = Integer.valueOf(values[2]);
                int idVehicle = Integer.valueOf(values[3]);

                CombinedInformation combinedInformation = new CombinedInformation(instance, idTrip, idDriver, idVehicle);
                solution.combinedInformationArrayList.add(combinedInformation);
            }

            // Update the current line to the next line
            line = buffer.readLine();
        }
    }


    public static void main(String[] args) throws IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips020_combPer0.1.txt");//test vehicle example

        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);

        SolutionReader solutionReader = new SolutionReader("solution_inst_nbCity05_Size180_Day1_nbTrips020_combPer0.1.txt",instance);
        Solution solution= solutionReader.readFile();
        System.out.println(solution);
    }

}
