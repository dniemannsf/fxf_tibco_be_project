package com.fedex.as.util;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import com.tibco.as.space.ASException;
import com.tibco.as.space.DateTime;
import com.tibco.as.space.FieldDef;
import com.tibco.as.space.InvokeOptions;
import com.tibco.as.space.Member;
import com.tibco.as.space.Space;
import com.tibco.as.space.SpaceDef;
import com.tibco.as.space.Tuple;
import com.tibco.as.space.browser.Browser;
import com.tibco.as.space.browser.BrowserDef;
import com.tibco.as.space.browser.BrowserDef.BrowserType;
import com.tibco.as.space.browser.BrowserDef.DistributionScope;
import com.tibco.as.space.browser.BrowserDef.TimeScope;
import com.tibco.as.space.remote.InvokeResult;
import com.tibco.as.space.remote.InvokeResultList;
import com.tibco.as.space.impl.ASSpace;
import com.tibco.as.space.impl.serializer.ASArrayBuffer;
import com.tibco.as.space.impl.serializer.ASTupleListHelper;
import com.tibco.cep.functions.channel.as.ASSpaceHelper;
import com.tibco.cep.functions.channel.as.MetaspaceHelper;
import com.tibco.cep.kernel.model.entity.Entity;
import com.tibco.cep.runtime.model.TypeManager;
import com.tibco.cep.runtime.model.element.Concept;
import com.tibco.cep.runtime.model.element.Property;
import com.tibco.cep.runtime.model.element.PropertyArray;
import com.tibco.cep.runtime.model.event.SimpleEvent;
import com.tibco.cep.runtime.model.exception.impl.BEExceptionImpl;
import com.tibco.cep.runtime.session.RuleSessionManager;
import com.tibco.be.model.functions.BEFunction;
import com.tibco.be.model.functions.BEPackage;
import com.tibco.be.model.functions.FunctionParamDescriptor;
import com.tibco.be.model.functions.FunctionDomain;

@BEPackage( catalog = "TIB", category = "ASUtil" )
public class ASHelper
{
	@BEFunction(name="invokeAllSeeders", 
		signature="InvokeResult[] invokeAllSeeders(String spaceName, String className, Tuple contextTuple)", 
		params={@FunctionParamDescriptor(name="spaceName", type="String", desc="Name of the metaspace and space separated by dot, e.g., DDS.SHIPMENT"),
			@FunctionParamDescriptor(name="className", type="String", desc="Java Class name of the MemberInvocable class."),
			@FunctionParamDescriptor(name="contextTuple", type="Tuple", desc="Context tuple passed to the remote invocation.")}, 
		freturn=@FunctionParamDescriptor(name="", type="InvokeResult[]", desc="Array of invocation results"), 
		version="5.1", see="", description="Invoke an AS remote method on all seeders.", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static Object invokeAllSeeders(String spaceName, String className, Object contextTuple) 
	{
		if (null == spaceName || !spaceName.contains(".")) 
		{
			throw new RuntimeException("Invalid spaceName " + spaceName + ": must be of format ms.space");
		}
		try 
		{
			// get leech connection to the specified space
			int dot = spaceName.indexOf(".");
			String ms = spaceName.substring(0, dot);
			String sp = spaceName.substring(dot+1);
			Space space = (Space) MetaspaceHelper.getSpace(ms, sp, false);
			Collection<Member> seeders = space.getSeeders();
			InvokeResultList results = space.invokeMembers(seeders, className, InvokeOptions.create().setContext((Tuple) contextTuple));
			if (results != null && results.hasError()) 
			{
				for (InvokeResult r : results) 
				{
					ASException ex = r.getError();
					if (ex != null) 
					{
						System.out.println("Remote error: " + ex.getMessage());
						ex.printStackTrace();
					}
				}
			}
			if (results != null && results.size() > 0) 
			{
				InvokeResult[] array = new InvokeResult[results.size()];
				results.toArray(array);
				return array;
			}
		} catch (ASException e) 
		{
			String msg = "Failed to invoke all seeders: " + spaceName;
			e.printStackTrace();
			throw new RuntimeException(msg, e);			
		}
		return null;
	}
	
    /**
     * Assert an event or concept into working memory.
     * @param entity The SimpleEvent/Concept to assert.
     * @throws RuntimeException
     */
    @BEFunction(
        name="assertObject", 
        signature="void assertObject(Object entity)", 
        params={
            @FunctionParamDescriptor(name="entity", type="Object", desc="The SimpleEvent/Concept to assert.")
        }, 
        freturn=@FunctionParamDescriptor(name="", type="void", desc=""),
        description="Assert an event or concept into working memory.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="assert(myConcept)")
    public static void assertObject( Object entity )
    {
    	if (entity == null){
    		return;
    	}
        Entity ent = null;
        try
        {
            ent = Entity.class.cast( entity );
            RuleSessionManager.getCurrentRuleSession().assertObject( ent, true );
            
        }
        catch( Exception e )
        {
        	String Exceptions = e.toString();
        	if(Exceptions.contains("Attempt to assert duplicate extIds")){
        			System.out.println("ExtID already exists for the Object "+entity);
        	}		
        	else{
        			System.out.println("Object Assetion Failed for "+entity);
        	}
        }
    }

    /**
     * Snapshot time-scope query on a space to fetch all entities satisfying specified filter.
     * @param space The Space object
     * @param filter The space filter string
     * @param entityUrl The Concept/SimpleEvent URL
     * @param queryLimit Max number of tuples to return
     * @return Array of SimpleEvent or Concept of the type specified by entityUrl
     * @throws RuntimeException
     */
    @BEFunction(
        name="querySpace", 
        signature="Object[] querySpace(Object space, String filter, String entityUrl, long queryLimit)", 
        params={
            @FunctionParamDescriptor(name="space", type="Object", desc="The space object returned by Metaspace.getSpace()"),
            @FunctionParamDescriptor(name="filter", type="String", desc="The space filter string."),
            @FunctionParamDescriptor(name="entityUrl", type="String", desc="The Concept/SimpleEvent URL."),
            @FunctionParamDescriptor(name="queryLimit", type="long", desc="Max number of tuples to return")
        }, 
        freturn=@FunctionParamDescriptor(
            name="",
            type="Object[]",
            desc="Array of SimpleEvent or Concept of the type specified by entityUrl."),
        description="Current timescope query on a space to fetch all entities satisfying the specified filter conditions. Return all if queryLimit < 0; return max of 10000 if queryLimit = 0; return max of 10*queryLimit otherwise.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="objArray = querySpace(Metaspace.getSpace(\"conveyance\",\"Shipment\",false), \"key = something\", \"/Common/Concepts/Shipment\", -1)")
    public static Object[] querySpace( Object space, String filter, String entityUrl, long queryLimit ) throws RuntimeException
    {
        Browser browser = null;
        String spaceName = "";
        try
        {
            Space sp = Space.class.cast( space );
            spaceName = sp.getName();
            BrowserDef def = BrowserDef.create( BrowserDef.NO_WAIT, TimeScope.SNAPSHOT, DistributionScope.ALL );
            long maxCount = 0;
            if (queryLimit < 0) {
            	def.setPrefetch( BrowserDef.PREFETCH_ALL );
            } else if (queryLimit == 0) {
            	def.setPrefetch(1000);
            	def.setQueryLimit(1000);
            	maxCount = 10000;
            } else {
            	def.setPrefetch(queryLimit);
            	def.setQueryLimit(queryLimit);
            	maxCount = 10*queryLimit;
            }
    		
            browser = sp.browse( BrowserType.GET, def, filter );

            ArrayList<Object> entities = new ArrayList<Object>();
            TypeManager mgr = RuleSessionManager.getCurrentRuleSession().getRuleServiceProvider().getTypeManager();

            Tuple tuple = browser.next();

            long count = 0;
            while( tuple != null && (0 == maxCount || count < maxCount))
            {
                //Entity entity = mgr.createEntity( entityUrl );
                //setEntityProperties( tuple, entity );
            	Entity entity = (Entity) tupleToEntity( tuple, entityUrl, null );
                
                entities.add( entity );
                tuple = browser.next();
                count++;
            }

            return entities.toArray();
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException(
            		"Failed to query space=" + spaceName + " filter=" + filter + " entityUrl=" + entityUrl, e );
        }
        finally
        {
            if( browser != null )
            {
                try
                {
                    browser.stop();
                }
                catch( ASException e )
                {
                    ;
                }
            }
        }
    }

    @BEFunction(
        name="querySpaceWithLimit", 
        signature="Object[] querySpaceWithLimit(Object space, String filter, String fieldName, long queryLimit)", 
        params={
        	@FunctionParamDescriptor(name="space", type="Object", desc="The space object returned by Metaspace.getSpace()"),
        	@FunctionParamDescriptor(name="filter", type="String", desc="The space filter string."),
        	@FunctionParamDescriptor(name="fieldName", type="String", desc="The name of the field to return from the tuple."),
        	@FunctionParamDescriptor(name="queryLimit", type="long", desc="Max number of tuples to return")
        }, 
        freturn=@FunctionParamDescriptor(
        	name="",
        	type="Object[]",
        	desc="specified field values from the tuples matching the the filter condition"),
        description="Current timescope query on a space to fetch specified number tuples matching the filter condition", 
        cautions="Tuples returned will be max of 10 times the queryLimit.",
        fndomain={FunctionDomain.ACTION},
        example="Object[] objArray = querySpaceWithLimit(Metaspace.getSpace(\"conveyance\",\"Shipment\",false), \"key = something\", \"pieceIdNbr\", 1000);")
    public static Object[] querySpaceWithLimit(Object space, String filter, String fieldName,
    		long queryLimit) throws RuntimeException {
    	Browser browser = null;
    	String spaceName = "";
    	long maxCount = queryLimit <= 0 ? 1000 : queryLimit;
    	try {
    		Space sp = Space.class.cast(space);
    		spaceName = sp.getName();
    		BrowserDef def = BrowserDef.create(BrowserDef.NO_WAIT,
    				TimeScope.CURRENT, DistributionScope.ALL);
    		def.setPrefetch(maxCount);
    		def.setQueryLimit(maxCount);
    		browser = sp.browse(BrowserType.GET, def, filter);

    		ArrayList<Object> entities = new ArrayList<Object>();
    		Tuple tuple = browser.next();
    		int count = 0;
    		while (tuple != null && count < 10*maxCount) {
    			Object value = tuple.get(fieldName);
    			entities.add(value);
    			tuple = browser.next();
    			count++;
    		}

    		return entities.toArray();
    	} catch (Exception e) {
    		e.printStackTrace();
    		throw new RuntimeException("Failed to query space=" + spaceName
    				+ " filter=" + filter + " query_limit=" + maxCount, e);
    	} finally {
    		if (browser != null) {
    			try {
    				browser.stop();
    			} catch (ASException e) {
    				;
    			}
    		}
    	}
    }	
    	
    @BEFunction(
    	name="filterGet", 
    	signature="Object[] filterGet(Object space, String filter, String entityUrl)", 
    	params={
    		@FunctionParamDescriptor(name="space", type="Object", desc="The space object returned by Metaspace.getSpace()."),
    		@FunctionParamDescriptor(name="filter", type="String", desc="The space filter string."),
    		@FunctionParamDescriptor(name="entityUrl", type="String", desc="The Concept/SimpleEvent URL.")
    	},
    	freturn=@FunctionParamDescriptor(
    		name="",
    		type="Object[]",
    		desc="Array of SimpleEvent or Concept of the type specified by entityUrl."),
    	description="Use filter-get to fetch all entities satisfying the specified filter conditions.", 
    	cautions="",
    	fndomain={FunctionDomain.ACTION},
    	example="objArray = filterGet(Metaspace.getSpace(\"conveyance\",\"Shipment\",false), \"key = something\", \"/Common/Concepts/Shipment\")")
	public static Object[] filterGet(Object space, String filter, String entityUrl) throws RuntimeException {
    	String spaceName = "";
    	try {
			ArrayList<Object> entities = new ArrayList<Object>();
			TypeManager mgr = RuleSessionManager.getCurrentRuleSession()
					.getRuleServiceProvider().getTypeManager();

			ASSpace sp = ASSpace.class.cast(space);
			spaceName = sp.getName();
			Collection<Tuple> result = sp.get(filter);
			if (null == result || result.isEmpty()) {
				return null;
			}

			for (Tuple tuple : result) {
				Entity entity = mgr.createEntity(entityUrl);
				setEntityProperties(tuple, entity);
				entities.add(entity);
			}
			return entities.toArray();
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed filtered get on space=" + spaceName
					+ " filter=" + filter + " entityUrl=" + entityUrl, e);
		}
	}

    @BEFunction(
    	name="clearSpace", 
    	signature="void clearSpace(Object space, String filter)", 
    	params={
    		@FunctionParamDescriptor(name="space", type="Object", desc="The Space object returned from Metaspace.getSpace()."),
    		@FunctionParamDescriptor(name="filter", type="String", desc="The filter string for tuples to be deleted.")},
    	freturn=@FunctionParamDescriptor(name="", type="void", desc=""),
    	description="clear tuples of the specified filter conditions.", 
    	cautions="",
    	fndomain={FunctionDomain.ACTION},
    	example="clearSpace(Metaspace.getSpace(\"ms\",\"mySpace\",false), \"key = something\")")
	public static void clearSpace(Object space, String filter) throws RuntimeException {
		String spaceName = "";
		try {
			ASSpace sp = ASSpace.class.cast(space);
			spaceName = sp.getName();
			sp.clear(filter);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to clear space="
				+ spaceName + " filter=" + filter, e);
		}
	}

    /**
     * Create browser on a space to fetch all entities satisfying specified filter
     * @param space
     * @param filter
     * @param type
     * @param timeout
     * @param prefetch
     * @return
     * @throws RuntimeException
     */
    @BEFunction(
        name="createBrowser",
        signature="Object createBrowser(Object space, String filter, String type, long timeout, long prefetch, long queryLimit)", 
        params={
            @FunctionParamDescriptor(name="space", type="Object", desc="The space object returned by Metaspace.getSpace()"),
            @FunctionParamDescriptor(name="filter", type="String", desc="The filter string for the query"),
            @FunctionParamDescriptor(name="type", type="String", desc="Browser type, G, T, or L for GET, TAKE, or LOCK"),
            @FunctionParamDescriptor(name="timeout", type="long", desc="milliseconds to wait for new records"),
            @FunctionParamDescriptor(name="prefatch", type="long", desc="Number of records to prefetch from each seeder"),
            @FunctionParamDescriptor(name="queryLimit", type="long", desc="Max number of records to return from each seeder")}, 
        freturn=@FunctionParamDescriptor(name="", type="Object", desc="The space browser"), 
        description="Create browser on a space to fetch all entities satisfying specified filter", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="")
    public static Object createBrowser( Object space, String filter, String type, long timeout, long prefetch, long queryLimit )
        throws RuntimeException
    {
        String spaceName = "";
        try {    
            Space sp = Space.class.cast( space );
            spaceName = sp.getName();
            BrowserDef def = BrowserDef.create( timeout );  // BrowserDef.NO_WAIT
            def.setPrefetch( prefetch );  // BrowserDef.PREFETCH_ALL
            def.setQueryLimit( queryLimit );
            def.setDistributionScope(DistributionScope.ALL);
            def.setTimeScope(TimeScope.CURRENT);
            BrowserType bType = BrowserType.GET;
            if( type != null && type.toUpperCase().startsWith( "T" ) ) {
                bType = BrowserType.TAKE;
                def.setTimeScope(TimeScope.SNAPSHOT);
            }
            else if( type != null && type.toUpperCase().startsWith( "L" ) ) {
                bType = BrowserType.LOCK;
                def.setTimeScope(TimeScope.SNAPSHOT);
            }
            return sp.browse( bType, def, filter );
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Failed to create browser for space " + spaceName + " filter=" + filter, e );
        }
    }

    /**
     * Returned entity is not automatically asserted.  Call assertObject to assert it into working memory if necessary.
     * @param browser
     * @param entityUrl
     * @return
     * @throws RuntimeException
     */
    @BEFunction(name="nextRecord", 
    	signature="Object nextRecord(Object browser, String entityUrl)", 
    	params={@FunctionParamDescriptor(name="browser", type="Object", desc="The Browser object returned by createBrowser(space, filter, timeout, prefetch)"),
    		@FunctionParamDescriptor(name="entityUrl", type="String", desc="The path and name of the returned events or concepts, e.g., /Comon/Concepts/Route")}, 
    	freturn=@FunctionParamDescriptor(name="", type="Object", desc="A SimpleEvent or Concept of the type specified by entityUrl"), 
    	description="Fetch the next record in a spact browser", 
    	cautions="Returned entity is not automatically asserted.  Call assertObject to assert it into working memory if necessary.",
    	fndomain={FunctionDomain.ACTION},
    	example="")
    public static Object nextRecord( Object browser, String entityUrl ) throws RuntimeException
    {
        try
        {
            Browser myBrowser = Browser.class.cast( browser );
            Tuple tuple = myBrowser.next();
            if( tuple != null )
            {
            	if (null == entityUrl) {
            		return tuple;
            	}
                TypeManager mgr = RuleSessionManager.getCurrentRuleSession().getRuleServiceProvider().getTypeManager();
                Entity entity = mgr.createEntity( entityUrl );
                setEntityProperties( tuple, entity );
                //Entity entity = (Entity) tupleToEntity( tuple, entityUrl, null );
                return entity;
            }
            else
            {
                return null;
            }
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Failed to fetch record of entityUrl=" + entityUrl, e );
        }
    }

    /**
     * Stop the space browser
     * @param browser
     * @throws RuntimeException
     */
    @BEFunction(
        name="stopBrowser",
        signature="void stopBrowser(Object browser)", 
        params={@FunctionParamDescriptor(
            name="browser",
            type="Object",
            desc="The Browser object returned by createBrowser(space, filter, timeout, prefetch)")}, 
        freturn=@FunctionParamDescriptor(name="", type="void", desc=""), 
        description="Stops the space browser and releases all resources used by it.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="")
    public static void stopBrowser( Object browser ) throws RuntimeException
    {
        try
        {
            Browser myBrowser = Browser.class.cast( browser );
            myBrowser.stop();
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Failed to stop space browser", e );
        }
    }

    @BEFunction(
    	name="wrapException", 
    	signature="Object wrapExceptioin(Object throwable)", 
    	params={@FunctionParamDescriptor(name="throwable", type="Object", desc="Java throwable to be wrapped")},
    	freturn=@FunctionParamDescriptor(
    		name="", type="Object", desc="Wrapped BE Exception."),
    	description="Wrap a Java throwable to BE Exception.", 
    	cautions="",
    	fndomain={FunctionDomain.ACTION},
    	example="")
	public static Object wrapException(Object throwable) {
		return BEExceptionImpl.wrapThrowable((Throwable) throwable);
	}

    @BEFunction(
    	name="invoke",
    	signature="Object invoke(Object space, String invocable, Object keyTuple, Object context, long timeout)", 
    	params={
    		@FunctionParamDescriptor(name="space", type="Object", desc="Space object returned by Metaspace.getSpace()"),
    		@FunctionParamDescriptor(name="invocable", type="String", desc="Class name of the invocable implementation"),
    		@FunctionParamDescriptor(name="keyTuple", type="Object", desc="The tuple containing all key fields, only the distribution key fields are used."),
    		@FunctionParamDescriptor(name="context", type="Object", desc="context tuple that specifies: Filter, and optionally QueryLimit, Prefetch, TimeScope, KeyOnly, Fields"),
    		@FunctionParamDescriptor(name="timeout", type="long", desc="milliseconds to wait for the invocation")}, 
    	freturn=@FunctionParamDescriptor(name="", type="Object", desc="InvokeResult object returned from seeder"), 
    	description="call an Invocable on the seeder specified by the keyTuple", 
    	cautions="",
    	fndomain={FunctionDomain.ACTION},
    	example="")
	public static Object invoke(Object space, String invocable,
			Object keyTuple, Object context, long timeout)
			throws RuntimeException {
		try {
			Space sp = Space.class.cast(space);
			InvokeOptions options = InvokeOptions.create();
			options.setContext((Tuple) context);
			if (timeout > 0) {
				options.setTimeout(timeout);
			}
			return sp.invoke((Tuple) keyTuple, invocable, options);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException("Failed to invoke " + invocable, e);
		}
	}

    @BEFunction(
    	name="deserializeTupleList",
    	signature="Object deserializeTupleList(Object blob, Object spaceDef)", 
    	params={
    		@FunctionParamDescriptor(name="blob", type="byte[]", desc="bytes containing list of Tuples to be deserialized"),
    		@FunctionParamDescriptor(name="spaceDef", type="SpaceDef", desc="spaceDef returned from Metaspace.getSpaceDef()")}, 
    	freturn=@FunctionParamDescriptor(name="", type="Collection<Tuple>", desc="List of tuples of the specified space"), 
    	description="Deserialize a blob to return a list of tuples", 
    	cautions="",
    	fndomain={FunctionDomain.ACTION},
    	example="")
	public static Object deserializeTupleList(Object blob, Object spaceDef)
			throws RuntimeException {
		try {
			byte[] bytes = (byte[]) blob;
			ASArrayBuffer buff = new ASArrayBuffer(bytes, 0, bytes.length);
			return ASTupleListHelper.deserialize(buff, (SpaceDef) spaceDef);
		} catch (Exception e) {
			e.printStackTrace();
			throw new RuntimeException(
					"Failed to invoke desearialize Tuple list blob.", e);
		}
	}

    /**
     * Convert a Space tuple to an specified event or concept.
     * @param tuple The space Tuple.
     * @param entityUrl The Concept/SimpleEvent URL.
     * @param extId The value of the extId for the event/concept.
     * @return Resulting SimpleEvent or Concept of the type specified by entityUrl.
     * @throws RuntimeException
     */
    @BEFunction(
        name="tupleToEntity",
        signature="Object tupleToEntity(Object tuple, String entityUrl, String extId)", 
        params={
            @FunctionParamDescriptor(name="tuple", type="Object", desc="The space Tuple."),
            @FunctionParamDescriptor(name="entityUrl", type="String", desc="The Concept/SimpleEvent URL."),
            @FunctionParamDescriptor(name="extId", type="String", desc="The value of the extId for the event/concept.")
        }, 
        freturn=@FunctionParamDescriptor(name="", type="Object",
                                         desc="Resulting SimpleEvent or Concept of the type specified by entityUrl."),
        description="Convert a Space tuple to an specified event or concept.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="obj = tupleToEntity(tuple, \"/Common/Concepts/Shipment\", \"SHIPMENT_123454678912_200075400\")")
    public static Object tupleToEntity( Object tuple, String entityUrl, String extId ) throws RuntimeException
    {
        try
        {
            TypeManager mgr = RuleSessionManager.getCurrentRuleSession().getRuleServiceProvider().getTypeManager();
            Entity entity = mgr.createEntity( entityUrl );
            Tuple tpl = (Tuple) tuple;
            setEntityProperties( tpl, entity );
            
            // fetch extId field from tuple if extId is not provided
            String eid = extId;
            if( null == eid && tpl.containsKey("extId") ) {
            	eid = tpl.getString( "extId" );
            }
            
            if( eid != null && !eid.isEmpty() )
            {
                if( entity instanceof Concept )
                {
                    ( (Concept)entity ).setExtId( eid );
                }
                else if( entity instanceof SimpleEvent )
                {
                    ( (SimpleEvent)entity).setExtId( eid );
                }
            }
            
            return entity;
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Failed to create entity from tuple", e );
        }
    }

    /**
     * Update the extId of a transient concept.
     * @param con The concept to be updated.
     * @param extId The value of the extId for the concept.
     */
    @BEFunction(
        name="setExtId",
        signature="void setExtId(Concept con, String extId)", 
        params={
            @FunctionParamDescriptor(name="con", type="Concept", desc="The concept to update."),
            @FunctionParamDescriptor(name="extId", type="String", desc="The value of the extId for the concept.")
        }, 
        freturn=@FunctionParamDescriptor(name="", type="void", desc=""),
        description="Set extId of a transient concept.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="setExtId(con, \"SHIPMENT_123454678912_200075400\")")
    public static void setExtId( Concept con, String extId )
    {
    	if (extId != null && extId.length() > 0) {
    		con.setExtId(extId);
    	}
    }

    /**
     * Set properties of a SimpleEvent or Concept using values of a Tuple.
     * @param tuple The space Tuple.
     * @param entity The Concept/SimpleEvent.
     * @throws RuntimeException
     */
    @BEFunction(
        name="updateEntity",
        signature="void updateEntity(Object tuple, Object entity)", 
        params={
            @FunctionParamDescriptor(name="tuple", type="Object", desc="The space Tuple."),
            @FunctionParamDescriptor(name="entity", type="Object", desc="The Concept/SimpleEvent.")
        }, 
        freturn=@FunctionParamDescriptor(name="", type="void", desc=""),
        description="Set properties of a SimpleEvent or Concept using values of a Tuple.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="")
    public static void updateEntity( Object tuple, Object entity ) throws RuntimeException
    {
        try
        {
            setEntityProperties( (Tuple)tuple, (Entity)entity );
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Failed to update entity", e );
        }
    }

    /**
     * Convert a concept or event to a tuple in a specified Space.
     * 
     * @param entity The concept/event
     * @param space The space name with meta-space name prefix.
     * @return Resulting Tuple of the type specified by space.
     * @throws RuntimeException
     */
    @BEFunction(
        name="entityToTuple",
        signature="Object entityToTuple(Object entity, String space)", 
        params={
            @FunctionParamDescriptor(name="entity", type="Object", desc="The concept/event"),
            @FunctionParamDescriptor(name="space", type="String", desc="The space name with metaspace name prefix.")
        }, 
        freturn=@FunctionParamDescriptor(
            name="",
            type="Object",
            desc="Resulting Tuple of the type specified by space."),
        description="Convert an Event or Concept to a tuple in a specified Space.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="obj = entityToTuple(shipment, \"conveyance.Shipment\")")
    public static Object entityToTuple( Object entity, String space ) throws RuntimeException
    {
        try
        {
            SpaceDef def = (SpaceDef)ASSpaceHelper.getSpaceDef( space );
            Collection<FieldDef> fields = def.getFieldDefs();
            return createTuple( (Entity)entity, fields ,space);

            //return createTuple( (Entity)entity, fields );
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Failed to create tuple in space " + space, e );
        }
    }

    /**
     * Convert a concept or event to a tuple in a specified Space.
     * 
     * @param entity The concept/event
     * @param space The space name with meta-space name prefix.
     * @return Resulting Tuple of the type specified by space.
     * @throws RuntimeException
     */
    @BEFunction(
        name="getEntityType",
        signature="String getEntityType(Object entity)", 
        params={
            @FunctionParamDescriptor(name="entity", type="Object", desc="The concept/event")
        }, 
        freturn=@FunctionParamDescriptor(
            name="",
            type="String",
            desc="The type of an event or concept."),
        description="Returns type of an event or concept, which is typically used as name of AS space.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="String t = getEntityType(shipment)")
    public static String getEntityType( Object entity ) throws RuntimeException
    {
        try
        {
            String t = ((Entity)entity).getType();
            int slash = t.lastIndexOf('/');
            return t.substring(slash+1, t.length());
        }
        catch( Exception e )
        {
            e.printStackTrace();
            throw new RuntimeException( "Object is not an event or concept", e );
        }
    }

    /**
     * Replace null fields in a newTuple with the corresponding value in an oldTuple, return the updated newTuple.
     * @param newTuple The new Tuple object.
     * @param oldTuple The old Tuple object
     * @return Resulting Tuple after merge.
     * @throws RuntimeException
     */
    @BEFunction(
        name="mergeTuples",
        signature="Object mergeTuples(Object newTuple, Object oldTuple)", 
        params={
            @FunctionParamDescriptor(name="newTuple", type="Object", desc="The new Tuple object."),
            @FunctionParamDescriptor(name="oldTuple", type="Object", desc="The old Tuple object.")
        }, 
        freturn=@FunctionParamDescriptor(
        	name="",
        	type="Object",
        	desc="Resulting Tuple after merge."),
            description="Replace null fields in a newTuple with the corresponding value in an oldTuple, return the updated newTuple.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="obj = mergeTuples(newTuple, oldTuple)")
    public static Object mergeTuples( Object newTuple, Object oldTuple ) throws RuntimeException
    {
        Tuple tuple = Tuple.create();
        Collection<String> fieldNames = ( (Tuple)newTuple ).getFieldNames();
        // add all new tuples
        for( String field : fieldNames )
        {
            if( ! ( (Tuple)newTuple).isNull( field ) )
            {
                tuple.put( field, ( (Tuple)newTuple ).get( field ) );
            }
        }
        // override with non-null old tuples
        fieldNames = ( (Tuple)oldTuple).getFieldNames();
        for( String field : fieldNames )
        {
            if( tuple.isNull( field ) )
            {
                tuple.put( field, ( (Tuple)oldTuple).get( field ) );
            }
        }
        return tuple;
    }
    
    /**
     * Return key field names of a space.
     * @param space The space object.
     * @return Object Array of Key fields.
     * @throws RuntimeException
     */
    @BEFunction(
            name="getKeyfields", 
            signature="Object[] getKeyfields(Object space)", 
            params={
                    @FunctionParamDescriptor(name="space", type="Object", desc="The space object returned by Metaspace.getSpace()."),
            },
            freturn=@FunctionParamDescriptor(
                    name="",
                    type="Object[]",
                    desc="Array of key fields for the specified space"),
            description="Use getKeyfields to fetch the key fields of the specified space", 
            cautions="",
            fndomain={FunctionDomain.ACTION},
            example="objArray = getKeyfields(Metaspace.getSpace(\"conveyance\",\"Shipment\",false))")
    public static Object[] getKeyfields(Object space) throws RuntimeException {
        String spaceName = "";
        try {
        
                    ASSpace sp = ASSpace.class.cast(space);
                    spaceName = sp.getName();
                    Collection<String> key = sp.getSpaceDef().getKeyDef().getFieldNames();
                    Object[] keyobj=key.toArray();
                    return keyobj;
            } catch (Exception e) {
                    e.printStackTrace();
                    throw new RuntimeException("Failed getkeyfields on space=" + spaceName
                                    );
            }
    }

    
    /**
     * Return all field values of a tuple.
     * @param tuple The Tuple object.
     * @return Formatted output of the Tuple fields.
     * @throws RuntimeException
     */
    @BEFunction(
        name="tupleToString", 
        signature="String tupleToString(Object tuple)", 
        params={
            @FunctionParamDescriptor(name="tuple", type="Object", desc="The Tuple object.")
        }, 
        freturn=@FunctionParamDescriptor(name="", type="String", desc="Formatted output of the Tuple fields."),
        description="Return all field values of a tuple.", 
        cautions="",
        fndomain={FunctionDomain.ACTION},
        example="")
    public static String tupleToString( Object tuple ) throws RuntimeException
    {
        if( null == tuple )
        {
            return null;
        }
        Tuple t = (Tuple)tuple;
        StringBuffer buff = new StringBuffer( "{" );
        Collection<String> fieldNames = t.getFieldNames();
        int count = fieldNames.size();
        for( String field : fieldNames )
        {
            if( t.isNull( field ) )
            {
                buff.append( field ).append( ": null" );
            }
            else
            {
                buff.append( field ).append( ": " ).append( t.get( field ) );
            }
            count--;
            if( 0 == count )
            {
                buff.append( "}" );
            }
            else
            {
                buff.append( ", " );
            }
        }

        return buff.toString();
    }

    private static void setEntityProperties( Tuple tuple, Entity entity ) throws Exception
    {
        if( entity instanceof Concept )
        {
            Concept c = (Concept)entity;
            Property[] props = c.getProperties();
            for( Property p : props )
            {
                String nm = p.getName();
//                System.out.println("setEntityProperties name=" + nm + " of type " + p.getClass().getName());
                if( ! tuple.isNull( nm ) )
                {
                	if (p instanceof PropertyArray) {
                		String value = tuple.getString( nm );
                		setConceptArrayProperty((PropertyArray) p, value);
                	} else {
                		setEntityProperty( tuple, c, nm );
                	}
                	
                }
                
            }
        }
        else if( entity instanceof SimpleEvent )
        {
            SimpleEvent evt = (SimpleEvent)entity;
            String[] props = evt.getPropertyNames();
            for( String p : props )
            {
                if( ! tuple.isNull( p ) )
                {
                    setEntityProperty( tuple, evt, p );
                }
            }
        }
    }

    /**
     * Split delimited string value, and add resulting values to an array property of a concept
     * 
     * @param prop the array property of a concept
     * @param value delimited string of values
     */
    private static void setConceptArrayProperty(PropertyArray prop, String value) {
    	if (null == value || value.length() == 0) {
    		return;
    	}
    	String[] tokens = value.split("\\|");
    	for (String v : tokens) {
//    		System.out.println("add to property " + prop.getName() + " value " + v);
    		if (prop instanceof com.tibco.cep.runtime.model.element.PropertyArrayString) {
    			prop.add(v);
    		} else if (prop instanceof com.tibco.cep.runtime.model.element.PropertyArrayBoolean) {
    			try {
    				prop.add(Boolean.valueOf(v));
    			} catch (Exception e) {
    				System.out.println("value is not Boolean: " + v);
    			}
    		} else if (prop instanceof com.tibco.cep.runtime.model.element.PropertyArrayDateTime) {
    			try {
    				//SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX");
    				SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
    				prop.add(df.parse(v));
    			} catch (Exception e) {
    				//System.out.println("value is not datetime of format 'yyyy-MM-dd'T'HH:mm:ss.SSSX': " + v);
    				System.out.println("value is not datetime of format 'yyyy-MM-dd'T'HH:mm:ss': " + v);
    			}    		
    		} else if (prop instanceof com.tibco.cep.runtime.model.element.PropertyArrayDouble) {
    			try {
    				prop.add(Double.valueOf(v));
    			} catch (Exception e) {
    				System.out.println("value is not Double: " + v);
    			}
    		} else if (prop instanceof com.tibco.cep.runtime.model.element.PropertyArrayInt) {
    			try {
    				prop.add(Integer.valueOf(v));
    			} catch (Exception e) {
    				System.out.println("value is not Integer: " + v);
    			}   		
    		} else if (prop instanceof com.tibco.cep.runtime.model.element.PropertyArrayLong) {
    			try {
    				prop.add(Long.valueOf(v));
    			} catch (Exception e) {
    				System.out.println("value is not Long: " + v);
    			}
    		}
    	}
    }
    
    private static void setEntityProperty( Tuple tuple, Entity entity, String property ) throws Exception
    {
        switch( tuple.getFieldType( property ) )
        {
        case STRING:
            entity.setPropertyValue( property, tuple.getString( property ) );
            break;
        case BOOLEAN:
            entity.setPropertyValue( property, tuple.getBoolean( property ) );
            break;
        case INTEGER:
            entity.setPropertyValue( property, tuple.getInt( property ) );
            break;
        case LONG:
            entity.setPropertyValue( property, tuple.getLong( property  ));
            break;
        case DOUBLE:
            entity.setPropertyValue( property, tuple.getDouble( property ) );
            break;
        case CHAR:
            entity.setPropertyValue( property, tuple.getChar( property ).toString() );
            break;
        case SHORT:
            entity.setPropertyValue( property, new Integer( tuple.getShort( property ).intValue() ) );
            break;
        case FLOAT:
            entity.setPropertyValue( property, new Double( tuple.getFloat( property ).doubleValue() ) );
            break;
        case DATETIME:
            entity.setPropertyValue( property, tuple.getDateTime( property ).getTime() );
            break;
        case BLOB:
        default:
            ;
        }
    }

    /**
     * Create a tuple from a concept/event given the field defs.
     * 
     * @param entity
     * @param fieldDefs
     * @return
     */
    private static Tuple createTuple( Entity entity, Collection<FieldDef> fieldDefs , String spaceName)
    {
        Tuple tuple = Tuple.create();
        int dot = spaceName.indexOf(".");
                String ms = spaceName.substring(0, dot);
                String sp = spaceName.substring(dot+1);
        Space space = (Space) MetaspaceHelper.getSpace(ms, sp, false);
        Object[] spaceKeyFields= getKeyfields(space);
        if( entity instanceof SimpleEvent )
        {
            SimpleEvent event = (SimpleEvent)entity;
            tuple.putString( "extId", event.getExtId() );
            for( FieldDef fieldDef : fieldDefs )
            {
                try
                {
                    Object value = event.getProperty( fieldDef.getName() );
              
                    if( value != null )
                    {
                        setTupleField( tuple, fieldDef, value );
                    }
                }
                catch( NoSuchFieldException e )
                {
                    // OK to skip if field does not exist in entity
                }
            }
            if(spaceKeyFields.length==1)
            {
                    tuple.putString( spaceKeyFields[0].toString(), event.getExtId() );
            }
        }
        else if( entity instanceof Concept )
        {
            Concept concept = (Concept)entity;
            tuple.putString( "extId", concept.getExtId() );
            
            for( FieldDef fd : fieldDefs )
            {
                    Object value = getPropertyValue( concept, fd.getName() );
//                    System.out.println("createTuple field name:" + fd.getName() + " value:" + value);
                    if( value != null )
                    {
                            setTupleField( tuple, fd, value );
                    }
            }
            if(spaceKeyFields.length==1)
            {
                    tuple.putString( spaceKeyFields[0].toString(), concept.getExtId() );
            }
        }

        return tuple;
    }

    /*private static Tuple createTuple( Entity entity, Collection<FieldDef> fieldDefs )
    {
        Tuple tuple = Tuple.create();

        if( entity instanceof SimpleEvent )
        {
            SimpleEvent event = (SimpleEvent)entity;
            tuple.putString( "extId", event.getExtId() );

            for( FieldDef fieldDef : fieldDefs )
            {
                try
                {
                    Object value = event.getProperty( fieldDef.getName() );
                    if( value != null )
                    {
                        setTupleField( tuple, fieldDef, value );
                    }
                }
                catch( NoSuchFieldException e )
                {
                    // OK to skip if field does not exist in entity
                }
            }
        }
        else if( entity instanceof Concept )
        {
            Concept concept = (Concept)entity;
            tuple.putString( "extId", concept.getExtId() );
            
            for( FieldDef fd : fieldDefs )
            {
            	Object value = getPropertyValue( concept, fd.getName() );
//            	System.out.println("createTuple field name:" + fd.getName() + " value:" + value);
            	if( value != null )
            	{
            		setTupleField( tuple, fd, value );
            	}
            }
        }

        return tuple;
    }
*/
    /**
     * Add a value to a tuple given its field def
     * 
     * @param tuple
     * @param fieldDef
     * @param value
     */
    private static void setTupleField( Tuple tuple, FieldDef fieldDef, Object value )
    {
        String fieldName = fieldDef.getName();

        switch( fieldDef.getType() )
        {
        case STRING:
            tuple.putString( fieldName, (String)value );
            break;
        case CHAR:
            tuple.putChar( fieldName, ( (String)value ).charAt(0) );
            break;
        case BOOLEAN:
            tuple.putBoolean( fieldName, (Boolean)value );
            break;
        case SHORT:
            tuple.putShort( fieldName, ( (Number)value ).shortValue() );
            break;
        case INTEGER:
            tuple.putInt( fieldName, (Integer)value );
            break;
        case LONG:
            tuple.putLong( fieldName, (Long)value );
            break;
        case DOUBLE:
            tuple.putDouble( fieldName, (Double)value );
            break;
        case FLOAT:
            tuple.putFloat( fieldName, ( (Number)value ).floatValue() );
            break;
        case DATETIME:
            tuple.putDateTime( fieldName, DateTime.create( (Calendar)value) );
            break;
        case BLOB:
        default:
            ;
        }
    }
    
    /**
     * Returns value of of a property in a concept.  Assume that properties are either primitive type, or array of primitive types.
     * array value is returned as a delimited string using "|" as the delimiter.
     * 
     * @param con the concept
     * @param propertyName the name of the property
     * @return value of the concept property
     */
    private static Object getPropertyValue(Concept con, String propertyName) {
     	Property prop = con.getProperty( propertyName );
     	if (null == prop) {
     		return null;
     	}
    	if (prop instanceof PropertyArray) {
    	   	// converts simple array to delimited string
    		StringBuilder sb = new StringBuilder();
    		Property[] items = con.getPropertyArray( propertyName ).toArray();
    		for (Property p : items) {
    			if (p instanceof com.tibco.cep.runtime.model.element.PropertyAtom) {
    				Object value = ((com.tibco.cep.runtime.model.element.PropertyAtom)p).getValue();
    				if (value != null) {
    					if (sb.length() > 0) {
    						sb.append("|");
    					}
        				sb.append(value.toString());
    				}
    			}
    		}
    		if (sb.length() > 0) {
    			return sb.toString();
    		} else {
    			return null;
    		}
    	} else {
    		return ((com.tibco.cep.runtime.model.element.PropertyAtom)prop).getValue();
    	}
    }
}
