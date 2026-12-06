package mobile;
public abstract class Mobile {
  public static native long connState();
  public static native String getUp();
  public static native String getDown();
  public static native void stop();
}
