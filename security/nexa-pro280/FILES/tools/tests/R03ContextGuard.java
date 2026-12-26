import com.sun.source.tree.*;
import com.sun.source.util.*;
import javax.tools.*;
import java.util.*;
import java.io.*;
/** Source AST guard: bare this inside an anonymous class is not the enclosing Activity. */
public class R03ContextGuard {
 public static void main(String[] args) throws Exception {
  JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
  int[] count={0}, bad={0};
  try(StandardJavaFileManager files=compiler.getStandardFileManager(null,null,null)){
   JavacTask task=(JavacTask) compiler.getTask(null,files,null,List.of("-proc:none"),null,files.getJavaFileObjectsFromStrings(Arrays.asList(args)));
   for(CompilationUnitTree unit:task.parse()){
    new TreePathScanner<Void,Void>(){
     @Override public Void visitMethodInvocation(MethodInvocationTree node,Void unused){
      String method=node.getMethodSelect().toString();
      if((method.startsWith("R03")||method.startsWith("UiKit."))&&!node.getArguments().isEmpty()&&node.getArguments().get(0).toString().equals("this")){
       count[0]++;
       for(TreePath p=getCurrentPath();p!=null;p=p.getParentPath()){
        if(p.getLeaf() instanceof ClassTree){
         ClassTree c=(ClassTree)p.getLeaf();
         if(c.getSimpleName().length()==0){
          System.err.println(unit.getSourceFile().getName()+": anonymous this passed to "+method);bad[0]++;
         }
         break;
        }
       }
      }
      return super.visitMethodInvocation(node,unused);
     }
    }.scan(unit,null);
   }
  }
  if(bad[0]!=0)throw new AssertionError("Invalid visual helper contexts: "+bad[0]);
  System.out.println("PASS: "+count[0]+" visual helper calls inspected for anonymous-class this");
 }
}
