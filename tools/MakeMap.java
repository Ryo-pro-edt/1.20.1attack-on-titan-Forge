import net.minecraftforge.srgutils.IMappingFile;
import java.io.File;
public class MakeMap {
  public static void main(String[] a) throws Exception {
    IMappingFile off2obf = IMappingFile.load(new File(a[0]));
    IMappingFile obf2srg = IMappingFile.load(new File(a[1]));
    IMappingFile m = off2obf.chain(obf2srg);
    m.write(new File(a[2]).toPath(), IMappingFile.Format.TSRG2, false);
    m.reverse().write(new File(a[3]).toPath(), IMappingFile.Format.TSRG2, false);
  }
}
