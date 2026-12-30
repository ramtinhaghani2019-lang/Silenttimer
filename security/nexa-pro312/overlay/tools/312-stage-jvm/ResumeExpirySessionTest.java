package com.example.silenttimer;
public final class ResumeExpirySessionTest {
  private static int n;
  private static void yes(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
  public static void main(String[] args){
    SessionState s=new SessionState();yes(s.token(0)==0&&s.expiredToken(0)==0);
    s.unlock(10,100);long t=s.token(10);yes(t!=0);yes(s.matches(t,109));yes(s.expiredToken(109)==0);
    yes(!s.matches(t,110));yes(s.expiredToken(110)==t);yes(s.expiredToken(500)==t);yes(s.invalidation()==0);
    s.unlock(501,100);long t2=s.token(501);yes(t2!=t&&t2!=0);yes(s.expiredToken(501)==0);yes(!s.matches(t,501));
    s.lock();yes(s.token(502)==0&&s.expiredToken(502)==0);yes(s.invalidation()==1);
    s.unlock(505,10);long t3=s.token(505);yes(s.expiredToken(515)==t3);s.lock();
    yes(s.expiredToken(550)==0);yes(s.invalidation()==2);
    s.unlock(551,10);yes(s.matches(s.token(551),560));yes(s.expiredToken(561)!=0);
    System.out.println("PASS "+n+" expiry versus explicit invalidation assertions");
  }
}
