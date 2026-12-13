import com.policypulse.notification.grpc.v1.*;
import io.grpc.*;
import io.grpc.stub.MetadataUtils;
import java.util.concurrent.TimeUnit;

/** Read-only live probe, run inside Notification's network namespace. */
public class GrpcStatusSmoke {
    static NotificationServiceGrpc.NotificationServiceBlockingStub stub(ManagedChannel channel,String token) {
        Metadata headers=new Metadata();
        if(token!=null) headers.put(Metadata.Key.of("authorization",Metadata.ASCII_STRING_MARSHALLER),"Bearer "+token);
        return NotificationServiceGrpc.newBlockingStub(channel).withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers));
    }
    static void expect(Status.Code expected,Runnable call) {
        try { call.run(); throw new AssertionError("Expected "+expected); }
        catch(StatusRuntimeException e) { if(e.getStatus().getCode()!=expected) throw new AssertionError("Expected "+expected+", got "+e.getStatus().getCode()); }
    }
    public static void main(String[] args) throws Exception {
        long id=Long.parseLong(args[0]);
        String token=System.getenv("NOTIFICATION_GRPC_AUTH_TOKEN");
        if(token==null||token.isBlank()) throw new IllegalStateException("Local gRPC token missing");
        ManagedChannel channel=ManagedChannelBuilder.forAddress("127.0.0.1",9093).usePlaintext().build();
        try {
            var request=GetNotificationStatusRequest.newBuilder().setNotificationId(id).build();
            expect(Status.Code.UNAUTHENTICATED,()->stub(channel,null).withDeadlineAfter(3,TimeUnit.SECONDS).getNotificationStatus(request));
            expect(Status.Code.UNAUTHENTICATED,()->stub(channel,"invalid").withDeadlineAfter(3,TimeUnit.SECONDS).getNotificationStatus(request));
            var authenticated=stub(channel,token);
            expect(Status.Code.INVALID_ARGUMENT,()->authenticated.getNotificationStatus(request));
            expect(Status.Code.NOT_FOUND,()->authenticated.withDeadlineAfter(3,TimeUnit.SECONDS).getNotificationStatus(GetNotificationStatusRequest.newBuilder().setNotificationId(Long.MAX_VALUE).build()));
            var result=authenticated.withDeadlineAfter(3,TimeUnit.SECONDS).getNotificationStatus(request);
            if(result.getNotificationId()!=id||result.getStatus()!=DeliveryStatus.SENT) throw new AssertionError("Expected preserved SENT notification");
            System.out.println("{\"passed\":true,\"notificationId\":"+id+",\"customerId\":"+result.getCustomerId()+",\"status\":\""+result.getStatus()+"\",\"checks\":[\"authenticated live GetNotificationStatus\",\"missing token rejected\",\"invalid token rejected\",\"deadline required\",\"unknown ID rejected\"]}");
        } finally { channel.shutdownNow().awaitTermination(5,TimeUnit.SECONDS); }
    }
}
