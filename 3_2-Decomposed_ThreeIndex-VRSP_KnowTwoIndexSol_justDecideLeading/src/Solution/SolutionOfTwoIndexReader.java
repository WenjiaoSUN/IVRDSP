package Solution;

import Instance.*;

import ilog.concert.IloException;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;

public class SolutionOfTwoIndexReader {
    private String fileName;
    private Instance instance;

    public SolutionOfTwoIndexReader(String fileName, Instance instance) throws FileNotFoundException, IloException {
        this.fileName = fileName;
        this.instance = instance;
    }

    public SolutionOfTwoIndex readFile() {// need to modify
        try {
            SolutionOfTwoIndex solutionOfTwoIndex = new SolutionOfTwoIndex();
            FileReader reader = new FileReader(fileName);
            BufferedReader bufferedReader = new BufferedReader(reader);
            //read the file
            String line = bufferedReader.readLine();//read the first line
            while (line.startsWith("//") || line.isEmpty()) {
                line = bufferedReader.readLine();
            }

            while (line != null && line.startsWith("vehicle")) {
                String[] values;
                values = line.split(" ");
                int index = 1;
                int idVehicle = Integer.valueOf(values[index]);
                VehicleRoute vehicleRoute = new VehicleRoute(instance, idVehicle);
                vehicleRoute.setIdVehicle(idVehicle);
                int nbTrips = Integer.valueOf(values[index + 1]);
                int idStartDepot = Integer.valueOf(values[index + 2]);
                int idEndDepot = Integer.valueOf(values[values.length - 1]);
                for (int i = index + 3; i < values.length - 1; i++) {
                    int idTrip = Integer.valueOf(values[i]);
                    Trip trip = instance.getTrip(idTrip);
                    vehicleRoute.addTripInVehicleRoute(trip);
                }
                solutionOfTwoIndex.addVehicleRoute(vehicleRoute);
                line = bufferedReader.readLine();
            }

            while (line.startsWith("//") || line.isEmpty()) {
                line = bufferedReader.readLine();
            }

            if (line != null) {
                while (line.startsWith("driver")) {
                    String[] values;
                    values = line.split(" ");
                    int index = 1;
                    int idDriver = Integer.valueOf(values[index]);
                    int nbTrips = Integer.valueOf(values[index + 1]);
                    int idStartDepot = Integer.valueOf(values[index + 2]);//same as ending depot
                    DriverSchedule driverSchedule = new DriverSchedule(instance, idDriver);
                    driverSchedule.setIdOfDepot(idStartDepot);
                    int indexAsStartingDepot = instance.getDepot(idStartDepot).getIndexOfDepotAsStartingPoint();
                    driverSchedule.setIndexDepotAsStartingPoint(indexAsStartingDepot);
                    int indexAsEndingDepot = instance.getDepot(idStartDepot).getIndexOfDepotAsEndingPoint();
                    driverSchedule.setIndexDepotAsEndingPoint(indexAsEndingDepot);
                    driverSchedule.setIdOfDriver(idDriver);
                    for (int j = index + 3; j < values.length - 1; j = j + 2) {
                        int idOfTrip = Integer.valueOf(values[j]);
                        Trip trip = instance.getTrip(idOfTrip);
                        int k = j + 1;
                        boolean whetherOperating = Boolean.parseBoolean(String.valueOf(values[k]));
                        TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(trip, whetherOperating);
                        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus);
                    }
                    solutionOfTwoIndex.addDriverSchedule(driverSchedule);
                    line = bufferedReader.readLine();
                }
            }

            while (line!=null&&(line.startsWith("//") || line.isEmpty())) {
                line = bufferedReader.readLine();
            }

            if (line != null) {
                while (line.startsWith("changeOver")) {
                    String[] values;
                    values = line.split(" ");
                    int index = 1;
                    int idDriver = Integer.valueOf(values[index]);
                    int idFirstTrip = Integer.valueOf(values[index + 1]);
                    int idSecondTrip = Integer.valueOf(values[index + 2]);
                    DriverChangeOverInfor driverChangeOverInfor = new DriverChangeOverInfor(idDriver, idFirstTrip, idSecondTrip);
                    solutionOfTwoIndex.addChangeOverInfor(driverChangeOverInfor);
                    line = bufferedReader.readLine();
                }
            }


            bufferedReader.close();
            reader.close();
            return solutionOfTwoIndex;

        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

    public static void main(String[] args) throws IOException, IloException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.03.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);
        SolutionOfTwoIndexReader solutionOfTwoIndexReader = new SolutionOfTwoIndexReader("twoIndexSPhaseSolution_inst_nbCity05_Size180_Day1_nbTrips050_combPer0.03.txt", instance);
        SolutionOfTwoIndex solutionOfTwoIndex = solutionOfTwoIndexReader.readFile();
        System.out.println(solutionOfTwoIndex);


    }

}

