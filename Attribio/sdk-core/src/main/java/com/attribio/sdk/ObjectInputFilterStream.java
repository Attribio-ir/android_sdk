package com.attribio.sdk;

import java.io.IOException;
import java.io.InputStream;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class ObjectInputFilterStream extends ObjectInputStream {
    static final Set<String> ALLOWED_CLASSES = new HashSet<>(Arrays.asList(
            "java.lang.Boolean",
            "java.lang.Double",
            "java.lang.Enum",
            "java.lang.Float",
            "java.lang.Integer",
            "java.lang.Long",
            "java.lang.Number",
            "java.lang.String",
            "java.util.ArrayList",
            "java.util.HashMap",
            "java.util.LinkedHashMap",
            "java.util.LinkedList",
            "com.attribio.sdk.ActivityKind",
            "com.attribio.sdk.ActivityPackage",
            "com.attribio.sdk.ActivityState",
            "com.attribio.sdk.AttribioAttribution",
            "com.attribio.sdk.EventMetadata"
    ));

    // Apps that ran the SDK before its rename stored their state under the old class names.
    private static final String LEGACY_PACKAGE_PREFIX = "com.yektanet.sdk.";
    private static final String LEGACY_NAME = "Yektanet";

    public ObjectInputFilterStream(InputStream in) throws IOException {
        super(in);
    }

    // Reads a class stored under its old name as the renamed class, so the state survives the update. The renamed
    // class's descriptor replaces the stored one, which holds only when both have the same fields; a state stored by
    // an SDK version with other fields fails to read, and the SDK starts afresh as before.
    @Override
    protected ObjectStreamClass readClassDescriptor() throws IOException, ClassNotFoundException {
        ObjectStreamClass storedDescriptor = super.readClassDescriptor();
        String storedName = storedDescriptor.getName();
        if (!storedName.startsWith(LEGACY_PACKAGE_PREFIX)) {
            return storedDescriptor;
        }
        String renamedName = ObjectInputFilterStream.class.getPackage().getName() + "."
                + storedName.substring(LEGACY_PACKAGE_PREFIX.length()).replace(LEGACY_NAME, "Attribio");
        if (!ALLOWED_CLASSES.contains(renamedName)) {
            return storedDescriptor;
        }
        ObjectStreamClass renamedDescriptor =
                ObjectStreamClass.lookup(Class.forName(renamedName, false, ObjectInputFilterStream.class.getClassLoader()));
        if (renamedDescriptor == null
                || renamedDescriptor.getSerialVersionUID() != storedDescriptor.getSerialVersionUID()) {
            return storedDescriptor;
        }
        return renamedDescriptor;
    }

    @Override
    protected Class<?> resolveClass(ObjectStreamClass desc) throws ClassNotFoundException, IOException {
        // Block any unknown classes
        if (!ALLOWED_CLASSES.contains(desc.getName())) {
            throw new InvalidClassException("Blocked deserialization", desc.getName());
        }
        return super.resolveClass(desc);
    }
}
