package benchmark;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.*;
import ilog.concert.IloException;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashMap;

public class BenchmarkNoDriverChangover {
        private static String directory = "instances"; // input in order to read the instances
        private static String scheduleDirectory = "schedules"; //input in order to read the schedules obtained from the first phase
        private static String routeDirectory="routes";// input this is to read the warmSolution getFrom extra constraints
        private static String outputFile = "results.csv";
        private static String solutionDirectory = "solutions";// in order to put the solutions in this direction
        private static PrintWriter writer;// output write in csv file
        private static PrintWriter writerSolution;//output write in txt

        public static void main(String[] args) throws IloException {
            read(args);
            try {
                solveFromFiles();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        public static void read(String[] args) {
            HashMap<String, String> options = new HashMap<>();
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                i++;
                String val = args[i];
                options.put(arg, val);
            }

            if (options.containsKey("-d")) {
                directory = options.get("-d");
            }

            if (options.containsKey("-schedules")) {
                scheduleDirectory= options.get("-schedules");
            }
            //Different2
            if(options.containsKey("-routes")){
                routeDirectory=options.get("-routes");
            }

            if (options.containsKey("-outF")) {
                outputFile = options.get("-outF");//output for csv
            }

            if(options.containsKey("-solutions")){
                solutionDirectory=options.get("-solutions");//output for txt
            }

        }

        public static void solveFromFiles() throws IloException, IOException {
            try {
                writer = new PrintWriter(outputFile);
            } catch (FileNotFoundException e) {
                throw new RuntimeException(e);
            }
            writer.println("name,minPlanTime,maxPlanTime,shortConTimeDriver,shortConTimeVehicle,maxDrivingTime,maxWorkingTime," +
                    "nbCities,nbTrips,maxPercentCombine,nbNodes,nbArcs,maxNbDriverAvailable,maxNbVehicleAvailable," +
                    "totalCost,totalFixedCost,totalFixedCostForVehicles,totalFixedCostForDrivers," +"totalIdleTimeCost,totalIdleCostForVehicles,totalIdleTimeCostForDrivers,"
                    +"totalChangeoverCost,"+"nbVehicles,nbDrivers,");
            writer.flush();// write it into the csv result file

            File f = new File(directory);

            if (f.isDirectory()) {
                File[] listOfFiles = f.listFiles();
                for (int i = 0; i < listOfFiles.length; i++) {
                    File fileI = listOfFiles[i];
                    String fileName = fileI.getName();// this is the instance file name

                    String scheduleFileName = "scheduleSolution_" + fileName;// read the schedules file according the corresponding instance file
                    String scheduleFilePath = scheduleDirectory + "\\" + scheduleFileName;
                    System.out.println(scheduleFilePath);
                    System.out.println(scheduleFileName);

                    String routeFileName = "routeSolution_" + fileName;// read the routes file according the corresponding instance file
                    String routeFilePath=routeDirectory+"\\"+routeFileName;
                    System.out.println(routeFilePath);
                    System.out.println(routeFileName);


                    String solutionFileName="mergeSolution_"+fileName;
                    File solutionFile = new File(solutionDirectory, solutionFileName);

                    try {
                        writerSolution = new PrintWriter(solutionFile);
                        if (fileName.startsWith("inst_") && fileName.endsWith(".txt")) {
                            InstanceReader instanceReader = new InstanceReader(fileI.getAbsolutePath());
                            Instance instance = instanceReader.readFile();

                            SchedulesReader schedulesReader = new SchedulesReader(scheduleFilePath, instance);
                            Schedules driverSchedules = schedulesReader.readFile();

                            RoutesReader routesReader= new RoutesReader(routeFilePath,instance);
                            Routes vehiclePaths=routesReader.readFile();


                            Solution solution=new Solution(instance,driverSchedules,vehiclePaths);
                            System.out.println("Check solution"+ solution);

                            //This part is to write the solution in a standard format in a txt
                            writerSolution.println("//instance");
                            writerSolution.println(instance.getNameOfInstance());

                            //This follow part is for the Excel part
                            writer.print(instance.getNameOfInstance() + ",");
                            writer.print("15" + ",");
                            writer.print(instance.getMaxPlanTime() + ",");
                            writer.print(instance.getShortConnectionTimeForDriver() + ",");
                            writer.print(instance.getShortConnectionTimeForVehicle() + ",");
                            writer.print(instance.getMaxDrivingTime() + ",");
                            writer.print(instance.getMaxWorkingTime() + ",");
                            writer.print(instance.getNbCities() + ",");
                            writer.print(instance.getNbTrips() + ",");
                            writer.print(instance.getMaxPercentageOfCombinedTrip() + ",");
                            writer.print(instance.getNbNodes() + ",");
                            writer.print(instance.getNbArcs() + ",");

                            writer.print(instance.getMaxNbDriverAvailable() + ",");
                            writer.print(instance.getMaxNbVehicleAvailable() + ",");

                                if (solution != null) {
                                    // this following part is for the output of Excel
                                    writer.print(solution.getTotalCost() + ",");
                                    writer.print(solution.getTotalFixedCost()+",");
                                    writer.print(solution.getFixedCostForAllVehiclesInPlanning() + ",");
                                    writer.print(solution.getFixedCostForAllDriversInPlanning()+",");
                                    writer.print(solution.getTotalIdleTimeCost()+",");
                                    writer.print(solution.getIdleTimeCostOfAllVehiclesInPlanning() + ",");
                                    writer.print(solution.getIdleTimeCostOfAllDriversInPlanning()+",");
                                    writer.print(solution.getTotalChangeoverCostForAllDriver()+",");
                                    writer.print(solution.getNbVehicleInSolution() + ",");
                                    writer.print(solution.getNbDriverInSolution()+",");


                                    //here is for the solution files
                                    writerSolution.println("//nbVehicles in the solution ");
                                    writerSolution.println(solution.getNbVehicleInSolution());
                                    writerSolution.println("//nbDrivers in the solution ");
                                    writerSolution.println(solution.getNbDriverInSolution());
                                    writerSolution.println("//total cost of solution");
                                    writerSolution.println(solution.getTotalCost());
                                    writerSolution.println("//vehicle paths in the solution: idVehicle, nbTrips, idStDepot, [idTrips], idEnDepot");
                                    for(int r = 0; r< solution.getNbVehicleInSolution(); r++){
                                        writerSolution.println("vehicle "+ solution.getPathForVehicles().get(r));
                                    }
                                    writerSolution.println("//driver schedules in the solution: idDriver, nbTrips, idStDepot, [idTrips]");
                                    for(int s=0;s<solution.getNbDriverInSolution();s++){
                                        writerSolution.println("driver "+solution.getPathForDrivers().get(s));
                                    }
                                    writerSolution.println("//combine parts: idTrip idDrivingDriver idLeadingVehicle");
                                    for(int c=0;c<solution.getCombineTripInfors().size();c++){
                                        writerSolution.println("combine "+solution.getCombineTripInfors().get(c) );
                                    }
                                } else {
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                    writer.print(0 + ",");
                                }
                            writer.println();
                            writer.flush();
                            writerSolution.println();
                            writerSolution.flush();

                        }
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
            writer.close();

        }


}
