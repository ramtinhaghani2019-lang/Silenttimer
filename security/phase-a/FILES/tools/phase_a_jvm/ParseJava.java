import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
public class ParseJava {
    public static void main(String[] args)throws Exception {
        JavaCompiler c=ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
        try(StandardJavaFileManager f=c.getStandardFileManager(diagnostics,null,null)){
            JavacTask t=(JavacTask)c.getTask(null,f,diagnostics,List.of("-proc:none"),null,f.getJavaFileObjectsFromStrings(Arrays.asList(args)));
            for(var unit:t.parse()){}
        }
        for(var d:diagnostics.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR){System.err.println(d);System.exit(1);}
        System.out.println("PASS Java parser: "+args.length+" files");
    }
}
