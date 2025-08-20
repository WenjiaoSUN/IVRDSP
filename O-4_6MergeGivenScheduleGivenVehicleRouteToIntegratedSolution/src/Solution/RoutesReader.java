package Solution;

import Instance.Instance;
import Instance.InstanceReader;
import Instance.Trip;
import ilog.concert.IloException;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;

public class RoutesReader {
    private String fileName;
    private Instance instance;


    public RoutesReader(String fileName, Instance instance)throws FileNotFoundException, IloException{
        this.fileName=fileName;
        this.instance=instance;
    }

    public Routes readFile(){
        try{
            Routes routes = new Routes(instance);
            FileReader reader= new FileReader(fileName);
            BufferedReader buffer= new BufferedReader(reader);
            // read the File
            String line = buffer.readLine();// read the firstline
            while(line.startsWith("//")||line.isEmpty()){
                line=buffer.readLine();
            }
            while (line!=null&&line.startsWith("vehicle")){
                String[] values;
                values=line.split(" ");
                int index =1;
                PathForVehicle pathForVehicle = new PathForVehicle(instance,Integer.valueOf(values[index]));
                pathForVehicle.setIdOfVehicle(Integer.valueOf(values[1]));

                for(int j=4;j<values.length-1;j++){
                    int idTrip=Integer.valueOf(values[j]);
                    Trip trip=instance.getTrip(idTrip);
                    pathForVehicle.addTripInVehiclePath(trip);
                }
                System.out.println(pathForVehicle);
                routes.addRoute(pathForVehicle);
                line=buffer.readLine();
            }
            buffer.close();
            reader.close();
            return routes;
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public static void main(String[] args) throws FileNotFoundException, IloException {
        InstanceReader instanceReader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt");
        Instance instance= instanceReader.readFile();
        RoutesReader routesReader= new RoutesReader("routeSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt",instance);
        Routes routes=routesReader.readFile();
        System.out.println(routes);

    }
}
