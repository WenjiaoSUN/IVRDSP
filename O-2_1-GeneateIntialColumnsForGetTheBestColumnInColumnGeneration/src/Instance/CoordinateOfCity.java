package Instance;

public class CoordinateOfCity {

    private double x;
    private double y;

    public CoordinateOfCity(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    @Override
    public String toString() {
        return "CoordinateOfCity{" +
                "x=" + x +
                ", y=" + y +
                '}';
    }


}
